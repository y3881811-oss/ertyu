package com.ertyu.engine

import android.util.Base64
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * 从 MHTML（Chrome / Edge「网页，单个文件」存档）里流式提取根 HTML。
 * 只把需要的 text/html 部分写到缓存文件，避免整包读进内存导致 OOM。
 */
object MhtmlExtractor {

    /** 提取成功后返回该部分的 Content-Location（作为 base URL，可能为空串）；失败返回 null */
    fun extractHtml(src: File, outFile: File): String? {
        return try {
            BufferedInputStream(src.inputStream()).use { input ->
                val top = readHeaders(input) ?: return@use null
                val ct = top["content-type"].orEmpty()
                val boundary = Regex("boundary\\s*=\\s*\"?([^\";\\r\\n]+)\"?", RegexOption.IGNORE_CASE)
                    .find(ct)?.groupValues?.get(1)?.trim() ?: return@use null
                val delim = "--$boundary"

                // 跳到第一个 boundary
                var line = readLine(input) ?: return@use null
                while (!String(line, Charsets.ISO_8859_1).startsWith(delim)) {
                    line = readLine(input) ?: return@use null
                }
                var result: String? = null
                var scanning = true
                while (scanning) {
                    val headers = readHeaders(input) ?: break
                    val type = headers["content-type"].orEmpty().lowercase()
                    if (type.startsWith("text/html")) {
                        val base = headers["content-location"].orEmpty()
                        result = if (copyBody(input, headers, outFile, delim)) base else null
                        scanning = false
                    } else {
                        // 跳过这个 part 的正文，直到下一个 boundary
                        var next: ByteArray? = readLine(input)
                        while (next != null && !String(next, Charsets.ISO_8859_1).startsWith(delim)) {
                            next = readLine(input)
                        }
                        if (next == null) scanning = false
                    }
                }
                result
            }
        } catch (_: Throwable) {
            null
        }
    }

    // ==================== 头部 ====================

    private fun readHeaders(input: InputStream): Map<String, String>? {
        val out = HashMap<String, String>()
        var lastKey: String? = null
        while (true) {
            val line = readLine(input) ?: return if (out.isEmpty()) null else out
            val s = String(line, Charsets.ISO_8859_1)
            if (s.isEmpty()) return out
            if ((s.startsWith(" ") || s.startsWith("\t")) && lastKey != null) {
                out[lastKey] = out[lastKey] + " " + s.trim()
            } else {
                val idx = s.indexOf(':')
                if (idx > 0) {
                    val k = s.substring(0, idx).trim().lowercase()
                    out[k] = s.substring(idx + 1).trim()
                    lastKey = k
                } else {
                    lastKey = null
                }
            }
        }
    }

    // ==================== 正文 ====================

    private fun copyBody(
        input: InputStream,
        headers: Map<String, String>,
        outFile: File,
        delim: String
    ): Boolean {
        val enc = headers["content-transfer-encoding"].orEmpty().lowercase()
        outFile.parentFile?.mkdirs()
        var foundEnd = false
        FileOutputStream(outFile).use { out ->
            while (true) {
                val line = readLine(input) ?: break
                if (String(line, Charsets.ISO_8859_1).startsWith(delim)) {
                    foundEnd = true
                    break
                }
                when (enc) {
                    "base64" -> decodeBase64Line(line, out)
                    "quoted-printable" -> decodeQpLine(line, out)
                    else -> {
                        out.write(line)
                        out.write('\n'.code)
                    }
                }
            }
        }
        return foundEnd
    }

    private fun decodeBase64Line(line: ByteArray, out: OutputStream) {
        try {
            val text = String(line, Charsets.ISO_8859_1)
            if (text.isBlank()) return
            out.write(Base64.decode(text, Base64.DEFAULT))
        } catch (_: Exception) {
        }
    }

    private fun decodeQpLine(line: ByteArray, out: OutputStream) {
        var i = 0
        val n = line.size
        var softBreak = false
        while (i < n) {
            val b = line[i].toInt() and 0xFF
            if (b == '='.code) {
                if (i + 1 >= n) {
                    softBreak = true
                    break
                }
                if (i + 2 < n) {
                    val h1 = hexVal(line[i + 1].toInt() and 0xFF)
                    val h2 = hexVal(line[i + 2].toInt() and 0xFF)
                    if (h1 >= 0 && h2 >= 0) {
                        out.write((h1 shl 4) or h2)
                        i += 3
                        continue
                    }
                }
                out.write(b)
                i++
            } else {
                out.write(b)
                i++
            }
        }
        if (!softBreak) out.write('\n'.code)
    }

    private fun hexVal(c: Int): Int = when (c) {
        in '0'.code..'9'.code -> c - '0'.code
        in 'a'.code..'f'.code -> c - 'a'.code + 10
        in 'A'.code..'F'.code -> c - 'A'.code + 10
        else -> -1
    }

    // ==================== 按行读字节 ====================

    private fun readLine(input: InputStream): ByteArray? {
        val buf = java.io.ByteArrayOutputStream(256)
        var any = false
        while (true) {
            val b = input.read()
            if (b < 0) return if (any) buf.toByteArray() else null
            any = true
            if (b == '\n'.code) {
                val bytes = buf.toByteArray()
                val end = if (bytes.isNotEmpty() && bytes[bytes.size - 1] == '\r'.code.toByte()) bytes.size - 1 else bytes.size
                return bytes.copyOf(end)
            }
            buf.write(b)
        }
    }
}
