package com.ertyu.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process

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
    val systemKb: Long = 0L
) {
    val totalKb: Long get() = totalPssKb.coerceAtLeast(1L)
}

/** 实时内存占用采集：Debug.MemoryInfo(PSS 构成) + ActivityManager(总 RSS/swap) */
object MemoryMonitorEngine {
    fun sample(context: Context): MemorySnapshot = try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = am.getProcessMemoryInfo(intArrayOf(Process.myPid())).firstOrNull()
        val mi = Debug.MemoryInfo()
        Debug.getMemoryInfo(mi)
        // getMemoryStat(key) 返回指定统计项的字符串值（API 23+），不是 Map
        fun kb(key: String): Long = mi.getMemoryStat(key)?.toLongOrNull() ?: 0L

        MemorySnapshot(
            totalPssKb = info?.totalPss?.toLong() ?: kb("summary.total-pss"),
            totalRssKb = kb("summary.rss"),
            swapKb = kb("summary.swap") + kb("summary.swap-pss"),
            javaHeapKb = kb("summary.java-heap"),
            nativeHeapKb = kb("summary.native-heap"),
            codeKb = kb("summary.code"),
            stackKb = kb("summary.stack"),
            graphicsKb = kb("summary.graphics"),
            privateOtherKb = kb("summary.private-other"),
            systemKb = kb("summary.system")
        )
    } catch (_: Throwable) {
        MemorySnapshot()
    }
}
