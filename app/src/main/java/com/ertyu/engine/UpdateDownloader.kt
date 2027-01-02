package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object UpdateDownloader {

    private const val CONNECT_TIMEOUT = 15000
    private const val READ_TIMEOUT = 30000
    private const val MIN_MULTI_BYTES = 2L * 1024 * 1024
    private const val MAX_RETRY = 3
    private const val UA = "EYU-FileManager"
    // 自适应线程数：4–64（文件大小 + 服务器实测并发能力）
    private const val MIN_THREADS = 4
    private const val MAX_THREADS = 64
    private const val MIN_BYTES_PER_THREAD = 512L * 1024
    private const val PROBE_BYTES = 1024
    private const val PROBE_TIMEOUT = 20000L

    suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT
                readTimeout = READ_TIMEOUT
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
        } catch (_: Exception) {
            null
        }
    }

    private fun open(url: String, range: String?): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT
            readTimeout = READ_TIMEOUT
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            if (range != null) setRequestProperty("Range", range)
        }

    private data class Probe(val total: Long, val rangeOk: Boolean)

    private fun probe(url: String): Probe {
        val conn = open(url, "bytes=0-0")
        return try {
            val code = conn.responseCode
            if (code == 206) {
                val total = conn.getHeaderField("Content-Range")
                    ?.substringAfterLast('/')?.trim()?.toLongOrNull() ?: -1L
                Probe(total, total > 0)
            } else {
                Probe(conn.contentLengthLong, false)
            }
        } catch (_: Exception) {
            Probe(-1, false)
        } finally {
            try { conn.disconnect() } catch (_: Exception) {}
        }
    }

    /**
     * 下载 App 更新：服务器支持 Range 且文件够大时用多线程分片，
     * 否则退回单线程断点续传。分片各自留 .partN，可跨次续传。
     */
    suspend fun download(
        url: String,
        dest: File,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dest.parentFile?.mkdirs()
            val legacyPart = File(dest.parentFile, dest.name + ".part")
            val p = probe(url)

            val useMulti = p.rangeOk && p.total >= MIN_MULTI_BYTES && !legacyPart.isFile
            if (useMulti) {
                // 自适应线程数 4–64：先按文件大小给上限，再实测服务器能承受几路并发
                var n = adaptiveThreads(url, p.total)
                AppLogger.i("Update", "自适应多线程：${ItemSizeEngine.format(p.total)}，$n 线程（范围 4-64）")
                while (true) {
                    cleanMultiParts(dest)
                    try {
                        if (n <= 1) {
                            singleDownload(url, dest, onProgress)
                        } else {
                            multiDownload(url, dest, p.total, n, onProgress)
                        }
                        break
                    } catch (e: UpdateCancelledException) {
                        throw e   // 用户取消，不重试
                    } catch (e: Exception) {
                        if (n <= 1) throw e
                        val next = maxOf(1, n / 2)
                        AppLogger.e("Update", "$n 线程下载失败，降到 $next 线程重试", e)
                        n = next
                    }
                }
            } else {
                if (p.rangeOk && legacyPart.isFile) {
                    AppLogger.i("Update", "发现旧的 .part，继续单线程续传")
                }
                singleDownload(url, dest, onProgress)
            }
        }
    }

    // ---------------- 自适应线程数 ----------------

    /** 每线程至少 512KB：文件 >=2MB 时线程数上限在 4..64，文件更小返回 1 */
    private fun idealThreadsForSize(total: Long): Int = when {
        total < MIN_MULTI_BYTES -> 1
        else -> (total / MIN_BYTES_PER_THREAD)
            .coerceIn(MIN_THREADS.toLong(), MAX_THREADS.toLong()).toInt()
    }

    /**
     * 自适应线程数：从 4 开始，服务器能承受就翻倍直到 64（同时受文件大小上限约束）；
     * 连 4 都不行就依次降 2、1。服务器正常时结果落在 4..64。
     */
    private suspend fun adaptiveThreads(url: String, total: Long): Int {
        val sizeCap = idealThreadsForSize(total)
        if (sizeCap <= 1) return 1
        var cur = minOf(MIN_THREADS, sizeCap)
        if (canHandle(url, cur)) {
            while (cur < sizeCap) {
                val next = minOf(cur * 2, sizeCap)
                if (next == cur) break
                if (canHandle(url, next)) cur = next else break
            }
            return cur
        }
        var lower = cur / 2
        while (lower >= 1) {
            if (canHandle(url, lower)) return lower
            lower /= 2
        }
        return 1
    }

    /** 同时发 n 个 1KB Range 请求，全部返回 206 且读满才认为服务器能承受 n 路并发 */
    private suspend fun canHandle(url: String, n: Int): Boolean = try {
        withTimeout(PROBE_TIMEOUT) {
            coroutineScope {
                (0 until n).map { i ->
                    async(Dispatchers.IO) {
                        val start = i.toLong() * PROBE_BYTES
                        val end = start + PROBE_BYTES - 1
                        val conn = open(url, "bytes=$start-$end")
                        try {
                            if (conn.responseCode != 206) return@async false
                            val buf = ByteArray(PROBE_BYTES)
                            var got = 0
                            conn.inputStream.use { input ->
                                while (got < PROBE_BYTES) {
                                    val len = input.read(buf, got, buf.size - got)
                                    if (len < 0) break
                                    got += len
                                }
                            }
                            got >= PROBE_BYTES
                        } finally {
                            try { conn.disconnect() } catch (_: Exception) {}
                        }
                    }
                }.awaitAll().all { it }
            }
        }
    } catch (_: Exception) {
        false
    }

    // ---------------- 多线程 ----------------

    private suspend fun multiDownload(
        url: String,
        dest: File,
        total: Long,
        threads: Int,
        onProgress: (Long, Long) -> Unit
    ) {
        val base = File(dest.parentFile, dest.name + ".part")
        val count = threads.coerceIn(1, MAX_THREADS)
        val segLen = (total + count - 1) / count
        val sizes = LongArray(count)
        var lastPercent = -1

        fun report() {
            val done = sizes.sum()
            val percent = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else -1
            if (percent != lastPercent) {
                lastPercent = percent
                onProgress(done.coerceAtMost(total), total)
            }
        }

        coroutineScope {
            (0 until count).map { i ->
                async(Dispatchers.IO) {
                    val start = i * segLen
                    val end = minOf(total - 1, start + segLen - 1)
                    if (start > end) return@async
                    val segFile = File(dest.parentFile, "${base.name}.$i")
                    // 断点：已有长度作为起点
                    if (segFile.isFile && segFile.length() > end - start + 1) {
                        segFile.delete()
                    }
                    sizes[i] = if (segFile.isFile) segFile.length() else 0L
                    report()

                    var attempt = 0
                    while (true) {
                        val have = if (segFile.isFile) segFile.length() else 0L
                        val want = end - start + 1
                        if (have >= want) return@async
                        val from = start + have
                        try {
                            val conn = open(url, "bytes=$from-$end")
                            val code = conn.responseCode
                            if (code != 206) {
                                conn.disconnect()
                                throw IllegalStateException("分片请求返回 $code")
                            }
                            conn.inputStream.use { input ->
                                FileOutputStream(segFile, true).use { out ->
                                    val buf = ByteArray(64 * 1024)
                                    while (true) {
                                        UpdatePause.checkOrPause()
                                        val n = input.read(buf)
                                        if (n < 0) break
                                        out.write(buf, 0, n)
                                        sizes[i] = segFile.length()
                                        report()
                                    }
                                }
                            }
                            conn.disconnect()
                        } catch (e: Exception) {
                            if (e is UpdateCancelledException) throw e
                            attempt++
                            AppLogger.e("Update", "分片 $i 第 $attempt 次失败", e)
                            if (attempt >= MAX_RETRY) throw e
                            delay(800L * attempt)
                        }
                    }
                }
            }.awaitAll()
        }

        // 合并分片
        val merged = base
        if (merged.exists()) merged.delete()
        FileOutputStream(merged).use { out ->
            val buf = ByteArray(256 * 1024)
            for (i in 0 until count) {
                val segFile = File(dest.parentFile, "${base.name}.$i")
                if (!segFile.isFile) continue
                segFile.inputStream().use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
            }
        }
        val expected = total
        if (merged.length() != expected) {
            throw IllegalStateException(
                "下载不完整（${ItemSizeEngine.format(merged.length())}/${ItemSizeEngine.format(expected)}），可重试继续"
            )
        }
        (0 until count).forEach { File(dest.parentFile, "${base.name}.$it").delete() }
        finish(merged, dest)
        onProgress(dest.length(), expected)
    }

    /** 清理所有可能残留的分片（0..63）与合并目标 .part */
    private fun cleanMultiParts(dest: File) {
        val base = File(dest.parentFile, dest.name + ".part")
        for (i in 0 until MAX_THREADS) File(dest.parentFile, "${base.name}.$i").delete()
        if (base.isFile) base.delete()
    }

    // ---------------- 单线程 ----------------

    private fun singleDownload(url: String, dest: File, onProgress: (Long, Long) -> Unit) {
        val part = File(dest.parentFile, dest.name + ".part")
        var existing = if (part.isFile) part.length() else 0L
        if (existing > 0) {
            AppLogger.i("Update", "发现未完成的下载（${ItemSizeEngine.format(existing)}），尝试续传")
        }

        val conn = open(url, if (existing > 0) "bytes=$existing-" else null)
        try {
            val code = conn.responseCode
            if (code != 200 && code != 206) throw IllegalStateException("下载失败：HTTP $code")

            var total = conn.contentLengthLong.coerceAtLeast(0L)
            val resumed = code == 206 && existing > 0
            if (!resumed) existing = 0L
            if (total > 0) total += existing
            if (!resumed && total in 1..1024) {
                throw IllegalStateException("下载到的内容异常（$total 字节）")
            }

            var done = existing
            var lastPercent = -1
            conn.inputStream.use { input ->
                FileOutputStream(part, resumed).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        UpdatePause.checkOrPause()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val percent = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else -1
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(done, total)
                        }
                    }
                }
            }

            if (part.length() <= 0) throw IllegalStateException("下载内容为空")
            if (total > 0 && part.length() < total) {
                throw IllegalStateException(
                    "下载不完整（${ItemSizeEngine.format(part.length())}/${ItemSizeEngine.format(total)}），可重试继续"
                )
            }
            finish(part, dest)
            onProgress(dest.length(), if (total > 0) total else dest.length())
        } finally {
            try { conn.disconnect() } catch (_: Exception) {}
        }
    }

    private fun finish(part: File, dest: File) {
        if (dest.exists()) dest.delete()
        if (!part.renameTo(dest)) {
            part.copyTo(dest, overwrite = true)
            part.delete()
        }
    }
}

/** 用户取消下载 */
class UpdateCancelledException : Exception("下载已取消")

/** 下载暂停/取消开关（由界面上「暂停/继续/取消」控制） */
object UpdatePause {
    @Volatile
    var paused: Boolean = false
    @Volatile
    var cancelled: Boolean = false

    /** 在下载循环里调用：被取消则抛异常，被暂停则阻塞等待（取消时立即退出等待） */
    fun checkOrPause() {
        while (paused && !cancelled) Thread.sleep(100)
        if (cancelled) throw UpdateCancelledException()
    }
}
