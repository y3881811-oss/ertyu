package com.ertyu

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.Color

/**
 * 新版语法高亮：OutputTransformation 直接在 buffer 上加样式，
 * 替代已弃用的 VisualTransformation。
 */
class SyntaxHighlightOutput(private val ext: String) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (ext !in SUPPORTED) return
        val text = originalText.toString()
        if (text.length > MAX_LEN) return  // 长文本不高亮（防 OOM）

        val markup = ext in MARKUP_EXTS
        if (markup) {
            TAG.findAll(text).forEach { addHighlight(this, it.range, C_KEYWORD) }
        }
        val commentRegex = when {
            markup -> HTML_COMMENT
            ext == "css" -> CSS_COMMENT
            else -> COMMENT
        }
        commentRegex.findAll(text).forEach { addHighlight(this, it.range, C_COMMENT) }
        STRING.findAll(text).forEach { addHighlight(this, it.range, C_STRING) }
        if (ext in CODE_EXTS) {
            KEYWORD.findAll(text).forEach { addHighlight(this, it.range, C_KEYWORD) }
        }
    }

    private fun addHighlight(buffer: androidx.compose.foundation.text.input.TextFieldBuffer,
                             range: IntRange, color: Color) {
        if (range.first in 0..buffer.length && range.last in range.first..buffer.length) {
            buffer.addStyle(SpanStyle(color = color), range.first, range.last + 1)
        }
    }

    companion object {
        private val C_KEYWORD = Color(0xFF0000FF)
        private val C_STRING = Color(0xFF008000)
        private val C_COMMENT = Color(0xFF808080)
        private const val MAX_LEN = 200_000
        private val SUPPORTED = setOf(
            "kt", "java", "kts", "xml", "json", "gradle", "properties", "yml", "yaml",
            "html", "htm", "xhtml", "svg", "css", "js"
        )
        private val MARKUP_EXTS = setOf("html", "htm", "xhtml", "xml", "svg")
        private val CODE_EXTS = setOf("kt", "java", "kts", "gradle")
        private val COMMENT = Regex("""(//.*|/\*[\s\S]*?\*/)""")
        private val HTML_COMMENT = Regex("""<!--[\s\S]*?-->""")
        private val CSS_COMMENT = Regex("""/\*[\s\S]*?\*/""")
        private val TAG = Regex("""<[^>]+>""")
        private val STRING = Regex("""("(?:\\.|[^"\\])*")""")
        private val KEYWORD = Regex("""\b(fun|val|var|class|object|interface|if|else|when|for|while|return|import|package|public|private|protected|override|open|abstract|suspend|data|sealed|companion|true|false|null|this|super|is|as|in|out|throw|try|catch|finally|new)\b""")
    }
}
