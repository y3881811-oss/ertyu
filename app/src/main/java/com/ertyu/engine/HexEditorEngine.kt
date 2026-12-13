package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Hex 字节编辑：先改内存副本，保存到临时文件成功后替换原文件 */
object HexEditorEngine {

    suspend fun read(file: File, limit: Int = 16 * 1024 * 1024): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val size = try { file.length() } catch (_: Exception) { -1L }
            if (size > limit) throw IllegalStateException("文件超过 ${limit / 1048576}MB，暂不支持编辑")
            val all = file.readBytes()
            if (all.size > limit) throw IllegalStateException("文件超过 ${limit / 1048576}MB，暂不支持编辑")
            all
        }
    }

    suspend fun save(file: File, bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(file.parentFile, ".${file.name}.hextmp")
            tmp.writeBytes(bytes)
            if (tmp.length() != bytes.size.toLong()) throw IllegalStateException("写入长度不符")
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            Unit
        }
    }

    fun format(bytes: ByteArray): List<String> {
        val lines = ArrayList<String>()
        var i = 0
        while (i < bytes.size) {
            val end = minOf(i + 16, bytes.size)
            val hex = StringBuilder()
            val ascii = StringBuilder()
            for (j in i until end) {
                hex.append("%02X ".format(bytes[j].toInt() and 0xFF))
                val c = bytes[j].toInt() and 0xFF
                ascii.append(if (c in 32..126) c.toChar() else '.')
                if (j - i == 7) hex.append(" ")
            }
            lines.add("%08X  %-49s %s".format(i, hex.toString().trim(), ascii))
            i = end
        }
        return lines
    }

    fun parse(hexLine: String, baseOffset: Int, current: ByteArray): Pair<Int, Byte>? {
        val parts = hexLine.trim().split(Regex("\\s+"))
        if (parts.isEmpty()) return null
        val offset = parts[0].toIntOrNull(16) ?: return null
        var idx = offset - baseOffset
        for (p in parts.drop(1)) {
            if (p == "|") break
            if (p.length != 2) continue
            val b = p.toIntOrNull(16) ?: continue
            if (idx in current.indices) return idx to b.toByte()
            idx++
        }
        return null
    }
}
