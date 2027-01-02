package com.ertyu.engine

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * 超大文本文件的分页编辑模型（独立新文件）。
 * - 页：按约 32KB 字节窗口切（对齐换行/字符边界），只把当前页解码进内存；
 * - 编辑：改动页以 \n 文本存在内存（piece 表思想：原文件页 + 改动页）；
 * - 保存：未改页从原文件原样拷贝字节（换行/BOM/编码不变），改动页按原编码和换行符写回。
 */
class ChunkedTextFile(
    val file: File,
    pageBytes: Int = 32 * 1024
) {
    private val pager = TextFilePager(file, pageBytes)

    val charset: Charset get() = pager.charset
    val charsetName: String get() = pager.charset.name()
    val size: Long get() = pager.size

    /** 原文件的换行符（改动页保存时用） */
    val eol: String
    private val bomBytes: ByteArray?

    private val edits = HashMap<Int, String>()
    private var totalPages = 0

    init {
        bomBytes = readBom()
        eol = detectEol()
    }

    val pageCount: Int get() = totalPages

    val dirty: Boolean get() = edits.isNotEmpty()
    val editedCount: Int get() = edits.size
    fun isEdited(index: Int): Boolean = edits.containsKey(index)

    /** 建完页索引（顺序读一遍文件）。放 IO 线程调用。 */
    fun prepare(): Int {
        totalPages = pager.pageCount()
        return totalPages
    }

    fun loadPageText(index: Int): String? =
        edits[index] ?: pager.readPageText(index)

    /** 记录一页的改动；和原页一样就删掉改动记录 */
    fun setPageText(index: Int, text: String) {
        val original = pager.readPageText(index)
        if (original != null && original == text) {
            edits.remove(index)
        } else {
            edits[index] = text
        }
    }

    /** 把改动写回原文件（临时文件 + 替换）。放 IO 线程调用。 */
    @Synchronized
    fun save(): Boolean {
        if (!dirty) return true
        val tmp = File(file.parentFile, ".${file.name}.bigedit_tmp")
        try {
            RandomAccessFile(file, "r").use { raf ->
                FileOutputStream(tmp).use { out ->
                    bomBytes?.let { out.write(it) }
                    for (i in 0 until totalPages) {
                        val edit = edits[i]
                        if (edit != null) {
                            out.write(convertEol(edit).toByteArray(charset))
                        } else {
                            val start = pager.pageStart(i)
                            val end = pager.pageEnd(i)
                            raf.seek(start)
                            val buf = ByteArray(64 * 1024)
                            var left = end - start
                            while (left > 0) {
                                val n = raf.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                                if (n <= 0) break
                                out.write(buf, 0, n)
                                left -= n
                            }
                        }
                    }
                }
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            edits.clear()
            return true
        } catch (_: OutOfMemoryError) {
            try { tmp.delete() } catch (_: Exception) {}
            return false
        } catch (_: Throwable) {
            try { tmp.delete() } catch (_: Exception) {}
            return false
        }
    }

    private fun convertEol(text: String): String = if (eol == "\n") text else text.replace("\n", eol)

    private fun readBom(): ByteArray? = try {
        val head = ByteArray(3)
        val n = file.inputStream().use { it.read(head, 0, 3) }
        when {
            n >= 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte() ->
                byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
            n >= 2 && head[0] == 0xFF.toByte() && head[1] == 0xFE.toByte() ->
                byteArrayOf(0xFF.toByte(), 0xFE.toByte())
            n >= 2 && head[0] == 0xFE.toByte() && head[1] == 0xFF.toByte() ->
                byteArrayOf(0xFE.toByte(), 0xFF.toByte())
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun detectEol(): String {
        val text = try {
            val bytes = file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                var off = 0
                while (off < buf.size) {
                    val n = input.read(buf, off, buf.size - off)
                    if (n < 0) break
                    off += n
                }
                buf.copyOf(off)
            }
            String(bytes, charset)
        } catch (_: Exception) {
            return "\n"
        }
        var crlf = 0
        var lf = 0
        var cr = 0
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\r') {
                if (i + 1 < text.length && text[i + 1] == '\n') {
                    crlf++
                    i++
                } else {
                    cr++
                }
            } else if (c == '\n') {
                lf++
            }
            i++
        }
        return when {
            crlf > 0 && crlf >= lf -> "\r\n"
            lf > 0 -> "\n"
            cr > 0 -> "\r"
            else -> "\n"
        }
    }
}
