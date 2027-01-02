package com.ertyu.engine

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStreamReader
import java.util.zip.ZipFile

/**
 * 内置 Office 文本预览（独立新文件）。
 * docx / xlsx / pptx 本质是 zip + XML，这里直接提取文本，不依赖第三方库；
 * 旧的 doc/xls/ppt 与 OFD 仍走「用其他应用打开」。
 */
object OfficeTextExtractor {

    data class Result(val text: String, val kind: String)

    val SUPPORTED_EXTS = setOf("docx", "xlsx", "pptx")

    fun supports(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in SUPPORTED_EXTS

    fun extract(file: File): Result? {
        val ext = file.extension.lowercase()
        if (ext !in SUPPORTED_EXTS) return null
        return try {
            ZipFile(file).use { zip ->
                when (ext) {
                    "docx" -> Result(docx(zip), "Word 文档")
                    "xlsx" -> Result(xlsx(zip), "Excel 表格")
                    "pptx" -> Result(pptx(zip), "PowerPoint 演示")
                    else -> null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    // ==================== docx ====================

    private fun docx(zip: ZipFile): String {
        val entry = zip.getEntry("word/document.xml") ?: return "（文档里没有 word/document.xml）"
        val sb = StringBuilder()
        zip.getInputStream(entry).use { input ->
            val p = Xml.newPullParser()
            p.setInput(InputStreamReader(input, Charsets.UTF_8))
            var event = p.eventType
            var inText = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (p.name) {
                        "t" -> inText = true
                        "tab" -> sb.append('\t')
                        "br", "cr" -> sb.append('\n')
                    }
                    XmlPullParser.TEXT -> if (inText) sb.append(p.text ?: "")
                    XmlPullParser.END_TAG -> when (p.name) {
                        "t" -> inText = false
                        "p" -> sb.append('\n')
                        "tc" -> sb.append('\t')
                        "tr" -> sb.append('\n')
                    }
                }
                event = p.next()
            }
        }
        return sb.toString().trim().ifEmpty { "（文档是空的）" }
    }

    // ==================== xlsx ====================

    private fun xlsx(zip: ZipFile): String {
        val shared = readSharedStrings(zip)
        val sheetNames = readSheetNames(zip)
        val sheets = zip.entries().asSequence()
            .filter { it.name.matches(Regex("xl/worksheets/sheet\\d+\\.xml")) }
            .sortedBy { Regex("(\\d+)").find(it.name)?.value?.toIntOrNull() ?: 0 }
            .toList()
        if (sheets.isEmpty()) return "（表格里没有工作表）"

        val sb = StringBuilder()
        sheets.forEachIndexed { idx, entry ->
            val name = sheetNames.getOrElse(idx) { "Sheet${idx + 1}" }
            sb.append("=== $name ===\n")
            zip.getInputStream(entry).use { input ->
                val p = Xml.newPullParser()
                p.setInput(InputStreamReader(input, Charsets.UTF_8))
                var event = p.eventType
                var cellType = ""
                var cellRef = ""
                val value = StringBuilder()
                val inline = StringBuilder()
                var inV = false
                var inT = false
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> when (p.name) {
                            "c" -> {
                                cellType = p.getAttributeValue(null, "t") ?: ""
                                cellRef = p.getAttributeValue(null, "r") ?: ""
                                value.clear()
                                inline.clear()
                            }
                            "v" -> inV = true
                            "t" -> inT = true
                        }
                        XmlPullParser.TEXT -> {
                            if (inV) value.append(p.text ?: "")
                            if (inT) inline.append(p.text ?: "")
                        }
                        XmlPullParser.END_TAG -> when (p.name) {
                            "v" -> inV = false
                            "t" -> inT = false
                            "c" -> {
                                val text = when (cellType) {
                                    "s" -> value.toString().toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                                    "inlineStr", "str" -> if (inline.isNotEmpty()) inline.toString() else value.toString()
                                    else -> value.toString()
                                }
                                if (text.isNotEmpty()) sb.append(if (cellRef.isBlank()) "" else "$cellRef: ").append(text).append("  ")
                            }
                            "row" -> sb.append('\n')
                        }
                    }
                    event = p.next()
                }
            }
            sb.append('\n')
        }
        return sb.toString().trim().ifEmpty { "（表格是空的）" }
    }

    private fun readSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val out = ArrayList<String>()
        zip.getInputStream(entry).use { input ->
            val p = Xml.newPullParser()
            p.setInput(InputStreamReader(input, Charsets.UTF_8))
            var event = p.eventType
            var cur = StringBuilder()
            var inSi = false
            var inT = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (p.name) {
                        "si" -> {
                            cur = StringBuilder()
                            inSi = true
                        }
                        "t" -> inT = true
                    }
                    XmlPullParser.TEXT -> if (inSi && inT) cur.append(p.text ?: "")
                    XmlPullParser.END_TAG -> when (p.name) {
                        "t" -> inT = false
                        "si" -> {
                            out.add(cur.toString())
                            inSi = false
                        }
                    }
                }
                event = p.next()
            }
        }
        return out
    }

    private fun readSheetNames(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/workbook.xml") ?: return emptyList()
        val out = ArrayList<String>()
        zip.getInputStream(entry).use { input ->
            val p = Xml.newPullParser()
            p.setInput(InputStreamReader(input, Charsets.UTF_8))
            var event = p.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && p.name == "sheet") {
                    p.getAttributeValue(null, "name")?.let { out.add(it) }
                }
                event = p.next()
            }
        }
        return out
    }

    // ==================== pptx ====================

    private fun pptx(zip: ZipFile): String {
        val slides = zip.entries().asSequence()
            .filter { it.name.matches(Regex("ppt/slides/slide\\d+\\.xml")) }
            .sortedBy { Regex("(\\d+)").find(it.name)?.value?.toIntOrNull() ?: 0 }
            .toList()
        if (slides.isEmpty()) return "（演示文稿里没有幻灯片）"

        val sb = StringBuilder()
        slides.forEachIndexed { idx, entry ->
            sb.append("=== 幻灯片 ${idx + 1} ===\n")
            zip.getInputStream(entry).use { input ->
                val p = Xml.newPullParser()
                p.setInput(InputStreamReader(input, Charsets.UTF_8))
                var event = p.eventType
                var inT = false
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> if (p.name == "t") inT = true
                        XmlPullParser.TEXT -> if (inT) sb.append(p.text ?: "")
                        XmlPullParser.END_TAG -> when (p.name) {
                            "t" -> inT = false
                            "p" -> sb.append('\n')
                        }
                    }
                    event = p.next()
                }
            }
            sb.append('\n')
        }
        return sb.toString().trim().ifEmpty { "（没有可显示的文本）" }
    }
}
