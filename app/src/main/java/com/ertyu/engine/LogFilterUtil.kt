package com.ertyu.engine

/**
 * 日志行过滤：系统噪声 + 本应用相关性。
 * LogcatCollector 与日志界面共用，保证两边显示一致。
 */
object LogFilterUtil {

    /** 无关的系统噪声（Vivo/厂商 ROM 常见） */
    val NOISE = listOf(
        "BackgroundFallback", "initVivoBgFallback", "VivoBgFallback",
        "jdwp agent", "persist.vendor.sys.activitylog",
        "Access denied finding property", "Unable to open '/dev/",
        "Failed to read property", "ioctl c0044901",
        "hotword", "MiuiSound", "AudioFlinger",
        // ART 虚拟机自动打印的 GC 日志，与本应用功能无关，纯噪声
        "GC freed", "concurrent copying GC", "AllocSpace objects", "LOS objects"
    )

    /** 本应用相关的 tag */
    val OWN_MARKERS = listOf("EYU_Log", "com.ertyu")

    /** 是否系统噪声（应丢弃） */
    fun isNoise(line: String): Boolean = NOISE.any { line.contains(it, ignoreCase = true) }

    /** 是否与本应用相关：本应用 tag 或堆栈续行 */
    fun isRelevant(line: String): Boolean {
        if (OWN_MARKERS.any { line.contains(it, ignoreCase = true) }) return true
        val t = line.trimStart()
        return t.startsWith("at ") || t.startsWith("Caused by:") ||
            t.startsWith("Suppressed:") || t.startsWith("... ")
    }

    /** 界面展示用的过滤：丢噪声 + 只留本应用相关，相同行去重 */
    fun filterForDisplay(lines: List<String>, max: Int = 600): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        lines.forEach { line ->
            if (isNoise(line) || !isRelevant(line)) return@forEach
            val key = line.replace(Regex("^\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\s+"), "")
            if (seen.add(key)) {
                out.add(line)
                if (out.size >= max) return@forEach
            }
        }
        return out.takeLast(max)
    }
}
