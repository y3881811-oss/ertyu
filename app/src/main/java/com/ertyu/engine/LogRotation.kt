package com.ertyu.engine

import java.io.File

/** 日志轮转：主文件超限后依次改名 app_x.log.1 / .2 ...，只保留最近 N 个 */
object LogRotation {

    const val DEFAULT_MAX_BYTES = 5L * 1024 * 1024
    const val DEFAULT_KEEP = 3

    /** 轮转目录下所有 app_*.log，返回是否发生了轮转 */
    fun rotate(dir: File, keep: Int = DEFAULT_KEEP): Boolean {
        val logs = dir.listFiles { f -> f.isFile && f.name.startsWith("app_") && f.name.endsWith(".log") }
            ?: return false
        var rotated = false
        logs.forEach { main ->
            if (main.length() <= DEFAULT_MAX_BYTES) return@forEach
            // 删最老的
            File(dir, "${main.name}.$keep").delete()
            // .(keep-1) -> .keep ... .1 -> .2
            for (i in keep - 1 downTo 1) {
                val src = File(dir, "${main.name}.$i")
                if (src.exists()) src.renameTo(File(dir, "${main.name}.${i + 1}"))
            }
            main.renameTo(File(dir, "${main.name}.1"))
            rotated = true
        }
        return rotated
    }

    /** 列出指定日期的日志（含轮转副本），按时间倒序 */
    fun filesForDate(dir: File, dateStr: String): List<File> {
        val prefix = "app_$dateStr.log"
        return (listOf(File(dir, prefix)) + (1..DEFAULT_KEEP).map { File(dir, "$prefix.$it") })
            .filter { it.isFile }
    }

    /** 目录下所有日志文件（含轮转） */
    fun allLogs(dir: File): List<File> =
        dir.listFiles { f -> f.isFile && f.name.startsWith("app_") && f.name.contains(".log") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
}
