package com.ertyu.engine

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * 大文本分页读取（只读，独立新文件）。
 * 按约 256KB 字节窗口切页，页边界尽量对齐到换行；只把当前页解码进内存，
 * 因此几十 MB 甚至上百 MB 的文本也能翻页阅读而不 OOM。
 */
class TextFilePager(
    private val file: File,
    private val pageBytes: Int = 256 * 1024
) {
    val size: Long = file.length()
    val charset: Charset = TextCodec.detectCharset(file)

    private val bomLength: Int = try {
        file.inputStream().use { input ->
            val b = ByteArray(3)
            val n = input.read(b, 0, 3)
            if (n >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) {
                3
            } else if (n >= 2 && ((b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()) ||
                    (b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()))
            ) {
                2
            } else {
                0
            }
        }
    } catch (_: Exception) {
        0
    }

    private val starts = ArrayList<Long>()
    private val ends = ArrayList<Long>()

    data class PagerPage(
        val index: Int,
        val lines: List<String>,
        val hasPrev: Boolean,
        val hasNext: Boolean,
        val totalPages: Int?
    )

    @Synchronized
    fun readPage(index: Int): PagerPage? {
        if (index < 0) return null
        if (!ensurePage(index)) return null
        val start = starts[index]
        val end = ends[index]
        val len = (end - start).toInt().coerceAtLeast(0)
        val buf = ByteArray(len)
        var read = 0
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(start)
            while (read < buf.size) {
                val n = raf.read(buf, read, buf.size - read)
                if (n < 0) break
                read += n
            }
        }
        val bytes = if (read == buf.size) buf else buf.copyOf(read)
        val text = String(bytes, charset)
        val lines = ArrayList<String>()
        var lineStart = 0
        for (i in text.indices) {
            if (text[i] == '\n') {
                lines.add(text.substring(lineStart, i).trimEnd('\r'))
                lineStart = i + 1
            }
        }
        if (lineStart < text.length) lines.add(text.substring(lineStart).trimEnd('\r'))
        if (lines.isEmpty() && text.isNotEmpty()) lines.add(text.trimEnd('\r'))

        val hasNext = ensurePage(index + 1)
        val total = if (ends.isNotEmpty() && ends.last() >= size) starts.size else null
        return PagerPage(index, lines, index > 0, hasNext, total)
    }

    /** 建完整个页索引并返回总页数（大文件会顺序读一遍，放 IO 线程） */
    @Synchronized
    fun pageCount(): Int {
        var i = 0
        while (ensurePage(i)) i++
        return starts.size
    }

    @Synchronized
    fun pageStart(index: Int): Long {
        ensurePage(index)
        return starts.getOrElse(index) { size }
    }

    @Synchronized
    fun pageEnd(index: Int): Long {
        ensurePage(index)
        return ends.getOrElse(index) { size }
    }

    /** 第 index 页的原始文本（保留行尾，换行统一成 \n），编辑/复制用 */
    @Synchronized
    fun readPageText(index: Int): String? {
        if (index < 0 || !ensurePage(index)) return null
        val start = starts[index]
        val end = ends[index]
        val len = (end - start).toInt().coerceAtLeast(0)
        val buf = ByteArray(len)
        var read = 0
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(start)
            while (read < buf.size) {
                val n = raf.read(buf, read, buf.size - read)
                if (n < 0) break
                read += n
            }
        }
        val bytes = if (read == buf.size) buf else buf.copyOf(read)
        val text = String(bytes, charset)
        return if ('\r' in text) text.replace("\r\n", "\n").replace('\r', '\n') else text
    }

    /** 确保第 index 页的起止偏移已计算；返回该页是否存在 */
    private fun ensurePage(index: Int): Boolean {
        while (starts.size <= index) {
            val start = if (ends.isEmpty()) bomLength.toLong() else ends.last()
            if (start >= size) return false
            val end = computePageEnd(start)
            if (end <= start) return false
            starts.add(start)
            ends.add(end)
        }
        return true
    }

    private fun computePageEnd(start: Long): Long {
        val remain = size - start
        if (remain <= 0) return start
        val want = minOf(pageBytes.toLong(), remain).toInt()
        val buf = ByteArray(want)
        var read = 0
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(start)
            while (read < want) {
                val n = raf.read(buf, read, want - read)
                if (n < 0) break
                read += n
            }
        }
        if (read <= 0) return start
        if (read < want || start + read >= size) return start + read
        val nl = lastNewlineEnd(buf, read)
        if (nl > 0) return start + nl
        val cut = safeCharCut(buf, read)
        return start + cut.coerceAtLeast(1)
    }

    /** 返回换行符之后的位置（字节偏移），没有换行返回 -1 */
    private fun lastNewlineEnd(buf: ByteArray, len: Int): Int {
        val name = charset.name().uppercase()
        if (name.startsWith("UTF-16")) {
            val le = name.endsWith("LE")
            var i = (len - 2) and 1.inv()
            while (i >= 0) {
                val a = buf[i].toInt() and 0xFF
                val b = buf[i + 1].toInt() and 0xFF
                val hit = if (le) a == 0x0A && b == 0x00 else a == 0x00 && b == 0x0A
                if (hit) return i + 2
                i -= 2
            }
            return -1
        }
        for (i in len - 1 downTo 0) {
            if ((buf[i].toInt() and 0xFF) == 0x0A) return i + 1
        }
        return -1
    }

    /** 没有换行时（超长单行）切在字符边界，避免把多字节字符劈开 */
    private fun safeCharCut(buf: ByteArray, len: Int): Int {
        val name = charset.name().uppercase()
        if (name.startsWith("UTF-16")) {
            var cut = len and 1.inv()
            if (cut >= 2) {
                val last = if (name.endsWith("LE")) {
                    ((buf[cut - 1].toInt() and 0xFF) shl 8) or (buf[cut - 2].toInt() and 0xFF)
                } else {
                    ((buf[cut - 2].toInt() and 0xFF) shl 8) or (buf[cut - 1].toInt() and 0xFF)
                }
                if (last in 0xD800..0xDBFF) cut -= 2
            }
            return cut.coerceAtLeast(2)
        }
        if (charset == StandardCharsets.UTF_8) {
            var i = len - 1
            while (i > 0 && (buf[i].toInt() and 0xC0) == 0x80) i--
            val lead = buf[i].toInt() and 0xFF
            val need = when {
                lead in 0xF0..0xF7 -> 4
                lead in 0xE0..0xEF -> 3
                lead in 0xC0..0xDF -> 2
                else -> 1
            }
            val cut = if (len - i >= need) len else i
            return if (cut <= 0) len else cut
        }
        if (name == "GBK" || name == "GB18030") {
            // 从页首（字符对齐）逐字符扫描，若最后一个首字节没有 trail 就把它留到下一页
            var i = 0
            var cut = len
            while (i < len) {
                val b = buf[i].toInt() and 0xFF
                if (b in 0x81..0xFE) {
                    if (i + 1 < len) {
                        i += 2
                    } else {
                        cut = i
                        i = len
                    }
                } else {
                    i += 1
                }
            }
            return if (cut <= 0) len else cut
        }
        return len
    }
}
