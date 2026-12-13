package com.ertyu.engine

import com.ertyu.model.ArchiveEntry
import net.lingala.zip4j.ZipFile
import java.io.BufferedOutputStream
import java.io.File

/**
 * 用 zip4j 读取 ZIP（支持加密 ZIP 的密码）。
 * 独立新文件；无密码的普通 ZIP 仍走 ArchiveBrowser 原 JDK 路径。
 * @throws IllegalStateException("PASSWORD_REQUIRED") 密码缺失或错误
 */
object Zip4jBrowser {
    fun list(file: File, password: String?): List<ArchiveEntry> {
        val zip = open(file, password)
        val result = ArrayList<ArchiveEntry>()
        zip.fileHeaders.forEach { h ->
            val path = h.fileName.replace('\\', '/')
            val isDir = h.isDirectory
            val name = if (isDir) path.trimEnd('/').substringAfterLast('/') else path.substringAfterLast('/')
            result.add(
                ArchiveEntry(
                    path = path,
                    name = name,
                    isDirectory = isDir,
                    size = if (isDir) 0L else h.uncompressedSize.coerceAtLeast(0L),
                    compressedSize = if (isDir) 0L else h.compressedSize.coerceAtLeast(0L),
                    depth = path.trimEnd('/').count { it == '/' }
                )
            )
        }
        result.sortWith(compareBy { it.path.lowercase() })
        return result
    }

    fun extractEntry(file: File, entryPath: String, outFile: File, password: String?) {
        val zip = open(file, password)
        val header = zip.getFileHeader(entryPath)
            ?: zip.fileHeaders.firstOrNull { it.fileName.replace('\\', '/') == entryPath }
            ?: throw IllegalArgumentException("找不到：$entryPath")
        outFile.parentFile?.mkdirs()
        BufferedOutputStream(outFile.outputStream()).use { out ->
            zip.getInputStream(header).use { it.copyTo(out, 64 * 1024) }
        }
    }

    private fun open(file: File, password: String?): ZipFile {
        val zip = ZipFile(file)
        if (!password.isNullOrEmpty()) zip.setPassword(password.toCharArray())
        if (zip.isEncrypted && password.isNullOrEmpty()) {
            throw IllegalStateException("PASSWORD_REQUIRED")
        }
        return zip
    }
}
