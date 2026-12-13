package com.ertyu.engine

import java.io.File

/** 把各种结果列表导出为文本/CSV 报告 */
object ReportExporter {

    fun exportPlain(files: List<File>, name: String, lines: List<String>): Result<File> = runCatching {
        val out = File(files.firstOrNull()?.parentFile ?: File("/storage/emulated/0"), name)
        out.writeText(lines.joinToString("\n"), Charsets.UTF_8)
        out
    }

    fun csvEscape(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n')) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else s
}
