package com.ertyu.engine

import com.ertyu.model.FileItem
import java.io.File

/** 把文件列表导出为 CSV / HTML 表格 */
object ListExporter {
    enum class Format { CSV, HTML }

    fun export(items: List<FileItem>, dir: File, format: Format): Result<File> = runCatching {
        val stamp = System.currentTimeMillis()
        val out = when (format) {
            Format.CSV -> File(dir, "EYU_List_$stamp.csv")
            Format.HTML -> File(dir, "EYU_List_$stamp.html")
        }
        val text = when (format) {
            Format.CSV -> buildCsv(items)
            Format.HTML -> buildHtml(items, dir.name)
        }
        out.writeText(text, Charsets.UTF_8)
        out
    }

    private fun buildCsv(items: List<FileItem>): String = buildString {
        appendLine("名称,类型,路径,大小,修改时间")
        items.forEach { f ->
            listOf(
                f.name,
                if (f.isDirectory) "目录" else (f.typeText.ifBlank { "文件" }),
                f.path, f.sizeText, f.lastModifiedText
            ).joinToString(",") { ReportExporter.csvEscape(it) }.let { appendLine(it) }
        }
    }

    private fun buildHtml(items: List<FileItem>, title: String): String = buildString {
        appendLine("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>EYU 列表 - $title</title>")
        appendLine("<style>body{font-family:sans-serif;margin:16px}table{border-collapse:collapse;width:100%}")
        appendLine("th,td{border:1px solid #ccc;padding:4px 8px;text-align:left;font-size:13px}th{background:#eee}</style></head><body>")
        appendLine("<h3>EYU 文件列表 - ${escape(title)}</h3><table>")
        appendLine("<tr><th>名称</th><th>类型</th><th>大小</th><th>修改时间</th></tr>")
        items.forEach { f ->
            appendLine("<tr><td>${escape(f.name)}</td><td>${if (f.isDirectory) "目录" else escape(f.typeText.ifBlank { "文件" })}</td>" +
                "<td>${escape(f.sizeText)}</td><td>${escape(f.lastModifiedText)}</td></tr>")
        }
        appendLine("</table></body></html>")
    }

    private fun escape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;")
}
