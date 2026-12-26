package com.ertyu.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process
import java.io.File

/** 一次内存快照 */
data class MemorySnapshot(
    val totalPssKb: Long = 0L,
    val totalRssKb: Long = 0L,
    val swapKb: Long = 0L,
    val javaHeapKb: Long = 0L,
    val nativeHeapKb: Long = 0L,
    val codeKb: Long = 0L,
    val stackKb: Long = 0L,
    val graphicsKb: Long = 0L,
    val privateOtherKb: Long = 0L,
    val systemKb: Long = 0L,
    val partsReliable: Boolean = true
) {
    val totalKb: Long get() = totalPssKb.coerceAtLeast(1L)
}

/**
 * 实时内存占用采集：
 * - 总 RSS 从 /proc/self/status 的 VmRSS 读（不依赖 memtrack HAL，最可靠）
 * - 总 PSS 从 ActivityManager.getProcessMemoryInfo() 读，异常偏小时用 VmRSS 兜底
 * - PSS 分项用 Debug.getMemoryInfo().getMemoryStat(key)；部分设备 memtrack 模块加载失败
 *   会导致分项接近 0，此时标记 partsReliable=false，避免饼图显示误导性数据
 */
object MemoryMonitorEngine {
    private fun procKb(key: String): Long = runCatching {
        File("/proc/self/status").readLines().firstOrNull { it.startsWith("$key:") }
            ?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull() ?: 0L
    }.getOrDefault(0L)

    fun sample(context: Context): MemorySnapshot = try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = am.getProcessMemoryInfo(intArrayOf(Process.myPid())).firstOrNull()
        val mi = Debug.MemoryInfo()
        Debug.getMemoryInfo(mi)
        fun kb(key: String): Long = mi.getMemoryStat(key)?.toLongOrNull() ?: 0L

        val rss = procKb("VmRSS")
        val amPss = info?.totalPss?.toLong() ?: 0L
        // memtrack 失效时 am PSS 会异常小（如几十 KiB），用 VmRSS 兜底
        val pss = if (amPss >= rss / 3) amPss else rss

        val java = kb("summary.java-heap")
        val native = kb("summary.native-heap")
        val code = kb("summary.code")
        val stack = kb("summary.stack")
        val graphics = kb("summary.graphics")
        val other = kb("summary.private-other")
        val system = kb("summary.system")
        val partsSum = java + native + code + stack + graphics + other + system
        // 分项总和明显小于总 PSS 说明 memtrack 不可用，标记不可靠
        val reliable = partsSum >= pss / 2

        MemorySnapshot(
            totalPssKb = pss,
            totalRssKb = rss,
            swapKb = procKb("VmSwap"),
            javaHeapKb = java, nativeHeapKb = native, codeKb = code,
            stackKb = stack, graphicsKb = graphics,
            privateOtherKb = other, systemKb = system,
            partsReliable = reliable
        )
    } catch (_: Throwable) {
        MemorySnapshot(totalRssKb = procKb("VmRSS"), totalPssKb = procKb("VmRSS"), partsReliable = false)
    }
}
