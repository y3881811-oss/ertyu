package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ReplaceResult(val replacedFiles: Int, val occurrences: Int, val failed: Int)

/** 全文搜索结果批量替换：把命中文件里的关键词全部替换 */
object ContentReplacer {

    suspend fun replace(
        files: Set<File>,
        from: String,
        to: String,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<ReplaceResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (from.isEmpty()) throw IllegalArgumentException("要替换的内容不能为空")
            var replacedFiles = 0
            var occurrences = 0
            var failed = 0
            files.forEachIndexed { index, file ->
                onProgress(index + 1, files.size)
                try {
                    val text = TextCodec.read(file) ?: throw IllegalStateException("读取失败")
                    val count = countOccurrences(text, from)
                    if (count > 0) {
                        // 先写临时文件再替换，避免写一半损坏
                        val tmp = File(file.parentFile, ".${file.name}.replacetmp")
                        tmp.writeText(text.replace(from, to), charset = Charsets.UTF_8)
                        if (!tmp.renameTo(file)) {
                            tmp.copyTo(file, overwrite = true)
                            tmp.delete()
                        }
                        TextCodec.charsetByPathForget(file.absolutePath)
                        replacedFiles++
                        occurrences += count
                    }
                } catch (e: Exception) {
                    AppLogger.e("ContentReplacer", "替换失败 ${file.name}", e)
                    failed++
                }
            }
            ReplaceResult(replacedFiles, occurrences, failed)
        }
    }

    private fun countOccurrences(text: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var idx = text.indexOf(needle)
        while (idx >= 0) {
            count++
            idx = text.indexOf(needle, idx + needle.length)
        }
        return count
    }
}
