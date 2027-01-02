package com.ertyu.engine

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * 文本编码自动识别：BOM → 严格 UTF-8 → GBK 兜底。
 * 写入时沿用打开时的编码，避免把 GBK 文件悄悄改成 UTF-8。
 */
object TextCodec {
    private val charsetByPath = HashMap<String, Charset>()

    /** 文件被外部改写后清掉缓存的编码 */
    fun charsetByPathForget(path: String) {
        charsetByPath.remove(path)
    }

    fun charsetOf(path: String): String =
        (charsetByPath[path] ?: StandardCharsets.UTF_8).name()

    /** 超过此大小的文本不整读进内存，避免 OOM（编辑器/预览等只需前面一部分） */
    const val MAX_READ_BYTES = 8L * 1024 * 1024
    const val SIZE_LIMIT_MESSAGE = "文件超过 8MB，未完整加载（防止闪退）。请用外部编辑器打开。"

    /** 只读文件开头探测编码（BOM → 严格 UTF-8 → GBK），不会整读大文件 */
    fun detectCharset(file: File): Charset {
        val head = try {
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                var off = 0
                while (off < buf.size) {
                    val n = input.read(buf, off, buf.size - off)
                    if (n < 0) break
                    off += n
                }
                buf.copyOf(off)
            }
        } catch (_: Exception) {
            ByteArray(0)
        }
        if (head.size >= 3 && head[0] == 0xEF.toByte() &&
            head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte()
        ) return StandardCharsets.UTF_8
        if (head.size >= 2) {
            if (head[0] == 0xFF.toByte() && head[1] == 0xFE.toByte()) return StandardCharsets.UTF_16LE
            if (head[0] == 0xFE.toByte() && head[1] == 0xFF.toByte()) return StandardCharsets.UTF_16BE
        }
        // 严格 UTF-8（末尾可能是被截断的半个字符，最多回退 3 字节）
        for (cut in 0..3) {
            if (head.size <= cut) break
            val len = head.size - cut
            try {
                val decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                decoder.decode(ByteBuffer.wrap(head, 0, len))
                return StandardCharsets.UTF_8
            } catch (_: Exception) {
            }
        }
        return try {
            Charset.forName("GBK")
        } catch (_: Exception) {
            StandardCharsets.UTF_8
        }
    }

    fun read(file: File): String? {
        // 先看文件大小再读，避免 readBytes 直接 OOM
        val size = try { file.length() } catch (_: Exception) { -1L }
        if (size > MAX_READ_BYTES) return SIZE_LIMIT_MESSAGE
        val bytes = try {
            file.readBytes()
        } catch (_: OutOfMemoryError) {
            return SIZE_LIMIT_MESSAGE
        } catch (_: Exception) {
            return null
        }
        if (bytes.isEmpty()) {
            charsetByPath[file.absolutePath] = StandardCharsets.UTF_8
            return ""
        }
        // UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            charsetByPath[file.absolutePath] = StandardCharsets.UTF_8
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        // UTF-16 BOM
        if (bytes.size >= 2) {
            val le = bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()
            val be = bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()
            if (le || be) {
                val cs = if (le) StandardCharsets.UTF_16LE else StandardCharsets.UTF_16BE
                charsetByPath[file.absolutePath] = cs
                return String(bytes, 2, bytes.size - 2, cs)
            }
        }
        // 严格 UTF-8
        return try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val text = decoder.decode(ByteBuffer.wrap(bytes)).toString()
            charsetByPath[file.absolutePath] = StandardCharsets.UTF_8
            text
        } catch (_: Exception) {
            // GBK 兜底（中文 Windows 文本常见）
            val gbk = try {
                Charset.forName("GBK")
            } catch (_: Exception) {
                null
            }
            if (gbk != null) {
                charsetByPath[file.absolutePath] = gbk
                String(bytes, gbk)
            } else {
                charsetByPath[file.absolutePath] = StandardCharsets.UTF_8
                String(bytes, StandardCharsets.UTF_8)
            }
        }
    }

    /**
     * 只读文件开头 maxBytes 字节（用于大文件只读预览），不会把整文件读进内存。
     * 返回 Pair(文本, 是否被截断)；失败返回 null。
     */
    fun readHead(file: File, maxBytes: Int = 512 * 1024): Pair<String, Boolean>? = try {
        if (!file.isFile) {
            null
        } else {
            val total = file.length()
            val limit = minOf(total, maxBytes.toLong()).toInt().coerceAtLeast(0)
            val buf = ByteArray(limit)
            var off = 0
            file.inputStream().use { input ->
                while (off < limit) {
                    val n = input.read(buf, off, limit - off)
                    if (n < 0) break
                    off += n
                }
            }
            val bytes = buf.copyOf(off)
            Pair(decodeHead(bytes), total > off)
        }
    } catch (_: Throwable) {
        null
    }

    /** 解码截断后的前缀：BOM → 容错 UTF-8（丢弃末尾被截断的半个字符）→ GBK */
    private fun decodeHead(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        if (bytes.size >= 2) {
            val le = bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()
            val be = bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()
            if (le || be) {
                val cs = if (le) StandardCharsets.UTF_16LE else StandardCharsets.UTF_16BE
                return String(bytes, 2, bytes.size - 2, cs)
            }
        }
        val utf8 = try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            null
        }
        if (utf8 != null) {
            if (!utf8.contains('\uFFFD')) return utf8
            // 只允许末尾一个替换符（截断的半个字符），其余情况按 GBK 再试
            if (utf8.endsWith("\uFFFD") && utf8.indexOf('\uFFFD') == utf8.length - 1) {
                return utf8.dropLast(1)
            }
        }
        return try {
            String(bytes, Charset.forName("GBK"))
        } catch (_: Exception) {
            String(bytes, StandardCharsets.UTF_8)
        }
    }

    fun write(file: File, content: String): Boolean = try {
        val cs = charsetByPath[file.absolutePath] ?: StandardCharsets.UTF_8
        file.parentFile?.mkdirs()
        file.writeBytes(content.toByteArray(cs))
        true
    } catch (_: Exception) {
        false
    }
}
