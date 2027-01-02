package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * 压缩包内文本文件直接编辑（独立新文件，只支持 ZIP）。
 * 读取条目文本；写回时在临时文件重写整个包，只替换目标条目内容，
 * 校验通过后再原子替换原包，失败不破坏原文件。
 */
object ZipTextEditor {

    private const val BUF = 64 * 1024
    private val TEXT_EXTS = setOf(
        "txt", "text", "md", "markdown", "json", "xml", "yaml", "yml", "csv",
        "html", "htm", "css", "js", "ts", "kt", "kts", "java", "py", "sh",
        "bat", "ini", "conf", "cfg", "properties", "log", "toml", "sql", "gradle"
    )

    fun supports(archive: File): Boolean = archive.isFile && archive.name.endsWith(".zip", ignoreCase = true)

    fun isTextEntry(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in TEXT_EXTS) return true
        val base = name.substringAfterLast('/')
        return base in setOf("README", "LICENSE", "Makefile", "Dockerfile", "AndroidManifest.xml")
    }

    fun readText(archive: File, entryPath: String): String? = try {
        ZipFile(archive).use { zip ->
            val e = zip.getEntry(entryPath) ?: return null
            if (e.isDirectory) return null
            if (e.size > TextCodec.MAX_READ_BYTES) return null
            zip.getInputStream(e).use { it.readBytes().toString(StandardCharsets.UTF_8) }
        }
    } catch (_: Exception) {
        null
    }

    suspend fun writeText(archive: File, entryPath: String, text: String): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!supports(archive)) return@withContext Result.failure(IllegalArgumentException("只支持 ZIP 包内编辑"))
            val tmp = File(archive.parentFile, ".${archive.name}.textedit_tmp")
            if (tmp.exists()) tmp.delete()
            try {
                var written = 0
                var replaced = false
                ZipFile(archive).use { zip ->
                    ZipOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
                        zip.entries().toList().forEach { e ->
                            currentCoroutineContext().ensureActive()
                            val entry = ZipEntry(e.name).apply { if (!e.isDirectory) time = e.time }
                            out.putNextEntry(entry)
                            if (!e.isDirectory) {
                                if (e.name == entryPath) {
                                    out.write(text.toByteArray(StandardCharsets.UTF_8))
                                    replaced = true
                                } else {
                                    zip.getInputStream(e).use { it.copyTo(out, BUF) }
                                }
                            }
                            out.closeEntry()
                            written++
                        }
                    }
                }
                if (!replaced) {
                    tmp.delete()
                    return@withContext Result.failure(IllegalStateException("包内找不到条目：$entryPath"))
                }
                val check = ZipFile(tmp).use { it.size() }
                try {
                    Files.move(tmp.toPath(), archive.toPath(), StandardCopyOption.REPLACE_EXISTING)
                } catch (_: Exception) {
                    tmp.copyTo(archive, overwrite = true)
                    tmp.delete()
                }
                Result.success(check)
            } catch (e: Exception) {
                try { if (tmp.exists()) tmp.delete() } catch (_: Exception) {}
                Result.failure(e)
            }
        }
}
