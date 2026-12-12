package com.ertyu.engine

import java.io.File
import java.io.RandomAccessFile

/**
 * 增量读取日志：记录每个文件的读取偏移，自动刷新时只读新增字节。
 * 文件被轮转/清空（长度变小）时重置偏移并整份重读。
 */
object LogTailReader {
    private val offsets = HashMap<String, Long>()

    /** 读取自上次以来的新增文本；first=true 表示首次全读 */
    fun readNew(file: File): String {
        if (!file.isFile) return ""
        val key = file.absolutePath
        val len = file.length()
        val old = offsets[key] ?: 0L
        if (len < old) {
            // 文件被轮转/清空：从头读
            offsets[key] = 0L
        }
        val start = offsets[key] ?: 0L
        if (len <= start) return ""
        return try {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(start)
                val bytes = ByteArray((len - start).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                val n = raf.read(bytes)
                offsets[key] = start + n.coerceAtLeast(0)
                if (n > 0) String(bytes, 0, n) else ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun reset() = offsets.clear()

    fun reset(file: File) {
        offsets.remove(file.absolutePath)
    }
}
