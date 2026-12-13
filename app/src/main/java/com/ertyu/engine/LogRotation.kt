package com.ertyu.engine

import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.GZIPInputStream

/** 日志轮转：主文件超限后依次改名 .1/.2/.3，老的压缩为 .gz 省空间 */
object LogRotation {

    const val DEFAULT_MAX_BYTES = 5L * 1024 * 1024
    const val DEFAULT_KEEP = 3

    fun rotate(dir: File, keep: Int = DEFAULT_KEEP): Boolean {
        val logs = dir.listFiles { f -> f.isFile && f.name.startsWith("app_") && f.name.endsWith(".log") }
            ?: return false
        var rotated = false
        logs.forEach { main ->
            if (main.length() <= DEFAULT_MAX_BYTES) return@forEach
            // 删最老的（明文与压缩都算）
            for (ext in listOf("", ".gz")) {
                File(dir, "${main.name}.$keep$ext").delete()
            }
            // .(keep-1) -> .keep（已压缩的也要跟着移动，保持压缩状态）
            for (i in keep - 1 downTo 1) {
                listOf("", ".gz").forEach { ext ->
                    val src = File(dir, "${main.name}.$i$ext")
                    if (src.exists()) src.renameTo(File(dir, "${main.name}.${i + 1}$ext"))
                }
            }
            main.renameTo(File(dir, "${main.name}.1"))
            // 把 .2 及更老的压缩（.1 保留明文便于查看）
            for (i in 2..keep) {
                val f = File(dir, "${main.name}.$i")
                if (f.isFile) {
                    val gz = File(dir, "${main.name}.$i.gz")
                    if (!gz.exists()) {
                        try {
                            GZIPOutputStream(FileOutputStream(gz).buffered()).use { out ->
                                f.inputStream().use { it.copyTo(out) }
                            }
                            f.delete()
                        } catch (_: Exception) { }
                    }
                }
            }
            rotated = true
        }
        return rotated
    }

    fun filesForDate(dir: File, dateStr: String): List<File> {
        val prefix = "app_$dateStr.log"
        val out = mutableListOf<File>()
        listOf(prefix).forEach { if (File(dir, it).isFile) out.add(File(dir, it)) }
        for (i in 1..DEFAULT_KEEP) {
            listOf("$prefix.$i", "$prefix.$i.gz").forEach {
                if (File(dir, it).isFile) out.add(File(dir, it))
            }
        }
        return out.sortedByDescending { it.lastModified() }
    }

    fun allLogs(dir: File): List<File> =
        dir.listFiles { f ->
            f.isFile && f.name.startsWith("app_") &&
                (f.name.contains(".log") || f.name.contains(".log."))
        }?.sortedByDescending { it.lastModified() } ?: emptyList()

    /** 读取日志文本，自动处理 .gz */
    fun readText(file: File): String = try {
        if (file.name.endsWith(".gz")) {
            GZIPInputStream(file.inputStream().buffered()).bufferedReader().use { it.readText() }
        } else file.readText()
    } catch (_: Exception) { "" }

    /** 逐行读取（自动处理 .gz） */
    fun readLines(file: File): List<String> = readText(file).lines()
}
