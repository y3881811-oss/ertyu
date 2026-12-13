package com.ertyu.engine

import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * 采集本应用自己的 logcat。
 *
 * 优先流式（logcat -v threadtime --pid=<pid> *:W）。
 * 部分 ROM 的流式通道会立刻 EOF，此时降级为「每 8 秒一次快照」。
 *
 * 判定规则很重要：能不能读到输出，看的是「快照有没有读到任何一行」，
 * 而不是「有没有本应用的行」——后者只能说明应用这段时间没打 W/E 日志。
 */
object LogcatCollector {
    private const val OWN_TAG = "EYU_Log"
    private const val DUMP_INTERVAL_MS = 8000L
    private const val MAX_SEEN = 3000
    private const val TAIL_LINES = 800

    private var collectJob: Job? = null
    private var process: java.lang.Process? = null
    private val seenLines = LinkedHashSet<String>()
    private var seenFile: java.io.File? = null

    private val lineRegex = Regex(
        """^\d{2}-\d{2}\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+\d+\s+([EWF])\s+(.+?)\s*:\s?(.*)$"""
    )

    private val NOISE = LogFilterUtil.NOISE

    private data class StreamResult(val captured: Int, val exit: Int, val ranMs: Long)
    private data class DumpResult(val total: Int, val own: Int, val exit: Int, val usedTail: Boolean)

    fun start() {
        if (collectJob != null) return
        // 加载上次已采集的行（避免应用重启后把历史 logcat 再写一遍）
        try {
            val ctx = com.ertyu.engine.AppLogger.appContext() ?: throw IllegalStateException("no context")
            val f = java.io.File(ctx.cacheDir, "eyu_seen_lines.txt")
            seenFile = f
            if (f.isFile) f.readLines().forEach { seenLines.add(it) }
        } catch (_: Exception) { }
        collectJob = CoroutineScope(Dispatchers.IO).launch {
            val pid = Process.myPid()
            AppLogger.sysLog("I", "logcat 监听启动 pid=$pid")

            // 用 tag 过滤而不是 --pid：应用重启后旧进程日志也能抓到（EYU_Log 是本应用的日志 tag）
            val streaming = stream(listOf("/system/bin/logcat", "-v", "threadtime", "com.ertyu:*"), pid)
            AppLogger.sysLog(
                "I",
                "logcat 流式结果：本应用其他来源 ${streaming.captured} 行，exit=${streaming.exit}，持续 ${streaming.ranMs}ms"
            )

            if (streaming.captured > 0 || streaming.ranMs >= 5000) {
                AppLogger.sysLog("W", "logcat 监听结束 exit=${streaming.exit}，本应用其他来源 ${streaming.captured} 行")
                collectJob = null
                return@launch
            }

            // ---- 流式不可用，改快照轮询 ----
            val first = dumpOnce(pid)
            if (first.total == 0) {
                AppLogger.sysLog(
                    "E",
                    "本机禁止读取 logcat：快照也读不到任何输出（exit=${first.exit}）。需要系统日志请用 Shizuku 引擎或 ADB"
                )
                collectJob = null
                return@launch
            }

            AppLogger.sysLog(
                "I",
                "快照模式可用（本次读到 ${first.total} 行，其中本应用 ${first.own} 行，tail=${first.usedTail}），开始每 ${DUMP_INTERVAL_MS / 1000}s 轮询"
            )
            var totalOwn = first.own
            while (collectJob?.isActive == true) {
                delay(DUMP_INTERVAL_MS)
                val r = dumpOnce(pid)
                totalOwn += r.own
            }
            AppLogger.sysLog("W", "logcat 快照轮询结束，本次共捕获本应用其他来源 $totalOwn 行")
            collectJob = null
        }
    }

    private suspend fun stream(cmd: List<String>, selfPid: Int): StreamResult {
        val startedAt = System.currentTimeMillis()
        var captured = 0
        try {
            val proc = Runtime.getRuntime().exec(cmd.toTypedArray())
            process = proc
            val errBuf = StringBuilder()
            val errThread = Thread {
                try {
                    BufferedReader(InputStreamReader(proc.errorStream)).forEachLine { errBuf.appendLine(it) }
                } catch (_: Exception) { }
            }.apply { isDaemon = true; start() }

            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null && collectJob?.isActive != false) {
                    if (handleLine(line, selfPid)) captured++
                    line = reader.readLine()
                }
            }
            errThread.join(1500)
            val exit = try { proc.waitFor() } catch (_: Exception) { -1 }
            val err = errBuf.toString().trim()
            if (err.isNotEmpty() && captured == 0) {
                AppLogger.sysLog("E", "logcat 错误输出: ${err.take(300)}")
            }
            return StreamResult(captured, exit, System.currentTimeMillis() - startedAt)
        } catch (t: Throwable) {
            AppLogger.sysLog("E", "logcat 无法启动: ${t.javaClass.simpleName} ${t.message}")
            return StreamResult(captured, -1, System.currentTimeMillis() - startedAt)
        } finally {
            try { process?.destroy() } catch (_: Exception) { }
            process = null
        }
    }

    /**
     * 一次快照。先用 -t 取尾部（避免整缓冲），命令报错再退回纯 -d。
     * 关键：能否读到日志看的是「命令正常执行 / 读到行」，而不是「有没有本应用的行」。
     */
    private suspend fun dumpOnce(selfPid: Int): DumpResult {
        // 1) 尾部 + --pid：只取本进程最后 N 行，避免被系统日志挤出窗口
        val pidTail = runDump(
            arrayOf(
                "/system/bin/logcat", "-v", "threadtime",
                "-t", TAIL_LINES.toString(), "com.ertyu:*"
            ),
            selfPid
        )
        if (pidTail.first > 0 || pidTail.third == 0) {
            return DumpResult(pidTail.first, pidTail.second, pidTail.third, true)
        }
        // 2) 尾部（不带 --pid），再按 pid 过滤
        val tail = runDump(
            arrayOf("/system/bin/logcat", "-v", "threadtime", "-t", TAIL_LINES.toString(), "*:W"),
            selfPid
        )
        if (tail.first > 0 || tail.third == 0) {
            return DumpResult(tail.first, tail.second, tail.third, true)
        }
        // 3) 尾部 + --pid，但不限制级别（应用可能只打了 I/D 日志）
        val anyLevel = runDump(
            arrayOf("/system/bin/logcat", "-v", "threadtime", "-t", TAIL_LINES.toString(), "--pid=$selfPid"),
            selfPid
        )
        if (anyLevel.first > 0 || anyLevel.third == 0) {
            return DumpResult(anyLevel.first, anyLevel.second, anyLevel.third, true)
        }
        // 4) 纯 -d 兜底
        val full = runDump(arrayOf("/system/bin/logcat", "-d", "-v", "threadtime", "*:W"), selfPid)
        return DumpResult(full.first, full.second, full.third, false)
    }

    private suspend fun runDump(cmd: Array<String>, selfPid: Int): Triple<Int, Int, Int> {
        var total = 0
        var own = 0
        var exit = -1
        try {
            val proc = Runtime.getRuntime().exec(cmd)
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    total++
                    if (handleLine(line, selfPid)) own++
                    line = reader.readLine()
                }
            }
            exit = try { proc.waitFor() } catch (_: Exception) { -1 }
        } catch (t: Throwable) {
            AppLogger.sysLog("E", "logcat 快照失败: ${t.javaClass.simpleName} ${t.message}")
        }
        return Triple(total, own, exit)
    }

    /** 返回 true 表示这一行被记录（只记录本应用 pid 的行，并按内容去重） */
    private fun handleLine(line: String, selfPid: Int): Boolean {
        if (LogFilterUtil.isNoise(line)) return false
        // EYU_Log 是 AppLogger 自己写的 tag，抓回来再写会造成重复；跳过
        if (line.contains(OWN_TAG)) return false

        val m = lineRegex.find(line)
        if (m != null) {
            val timeStr = m.groupValues[1]
            val level = m.groupValues[3]
            val tag = m.groupValues[4].trim()
            val msg = m.groupValues[5].trimEnd()
            // 本应用日志：EYU_Log tag / com.ertyu 包 tag，或当前 pid
            val pid = m.groupValues[2].toIntOrNull()
            val isOwn = tag == OWN_TAG || tag.startsWith("com.ertyu") || pid == selfPid
            if (!isOwn) return false
            val key = "$timeStr|$level|$tag|$msg"
            if (!rememberLine(key)) return false
            AppLogger.sysLog(level, "[$timeStr][$tag] $msg")
            return true
        }

        val t = line.trimStart()
        if (t.startsWith("at ") || t.startsWith("Caused by:") ||
            t.startsWith("Suppressed:") || t.startsWith("... ")
        ) {
            if (!rememberLine("raw|$line")) return false
            AppLogger.sysLogRaw(line.trimEnd())
            return true
        }
        return false
    }

    private fun rememberLine(key: String): Boolean {
        if (seenLines.size > MAX_SEEN) {
            seenLines.clear()
            try { seenFile?.writeText("") } catch (_: Exception) { }
        }
        val added = seenLines.add(key)
        if (added) {
            try { seenFile?.appendText(key + "\n") } catch (_: Exception) { }
        }
        return added
    }

    fun stop() {
        try { process?.destroy() } catch (_: Exception) { }
        process = null
        collectJob?.cancel()
        collectJob = null
    }
}
