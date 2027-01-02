package com.ertyu.engine

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.BufferedOutputStream
import java.io.File
import java.nio.charset.Charset

object ZipEngine {

    private const val TAG = "ZipEngine"

    suspend fun extract(
        zipFile: File,
        targetDir: File,
        password: String? = null,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!targetDir.exists()) targetDir.mkdirs()

            val zip = ZipFile(zipFile)
            try {
                zip.setCharset(Charset.forName("UTF-8"))
            } catch (e: Exception) {
                zip.setCharset(Charset.forName("GBK"))
            }

            if (zip.isEncrypted && password.isNullOrEmpty()) {
                return@withContext Result.failure(IllegalStateException("PASSWORD_REQUIRED"))
            }

            if (!password.isNullOrEmpty()) {
                zip.setPassword(password.toCharArray())
            }

            val headers = zip.fileHeaders
            val total = headers.size
            onProgress(0, total)

            var current = 0
            for (header in headers) {
                val outFile = File(targetDir, header.fileName)
                // 防 Zip Slip 路径穿越
                if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath)) {
                    continue
                }

                try {
                    zip.extractFile(header, targetDir.absolutePath)
                } catch (e: ZipException) {
                    if (e.message?.contains("Wrong Password", ignoreCase = true) == true) {
                        return@withContext Result.failure(IllegalStateException("密码错误"))
                    }
                    // 记录错误但不中断
                    Log.e(TAG, "解压单个文件失败: ${header.fileName}", e)
                } catch (t: Throwable) {
                    Log.e(TAG, "未知错误: ${header.fileName}", t)
                }

                current++
                onProgress(current, total)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.e(TAG, "解压过程发生严重错误", t)
            Result.failure(t)
        }
    }

    suspend fun compress(
        sources: List<File>,
        targetZip: File,
        password: String? = null,
        compressionLevel: Int = 5,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (targetZip.exists()) targetZip.delete()

            // 逐条目收集（含目录本身），条目名用 / 分隔，保持与 zip4j addFolder 一致的结构
            val entries = mutableListOf<Pair<File, String>>()
            sources.forEach { src ->
                if (src.exists()) collectEntries(src, src.name, entries)
            }
            if (entries.isEmpty()) throw IllegalArgumentException("没有可压缩的内容")
            val total = entries.size
            onProgress(0, total)

            val level = when {
                compressionLevel >= 8 -> CompressionLevel.MAXIMUM
                compressionLevel <= 3 -> CompressionLevel.FASTEST
                else -> CompressionLevel.NORMAL
            }

            // 一次建包、逐条目写入：每写完一个条目就回调进度，避免 addFolder 整个目录只报一次
            ZipOutputStream(
                BufferedOutputStream(targetZip.outputStream()),
                password?.takeIf { it.isNotEmpty() }?.toCharArray(),
                Charset.forName("UTF-8")
            ).use { out ->
                var current = 0
                for ((file, entryName) in entries) {
                    val params = ZipParameters().apply {
                        fileNameInZip = if (file.isDirectory) "$entryName/" else entryName
                        entrySize = if (file.isDirectory) 0L else file.length()
                        lastModifiedFileTime = file.lastModified()
                        if (file.isDirectory) {
                            // 目录条目没有数据，本地头里的 0 尺寸/CRC 已经准确，不需要数据描述符
                            setWriteExtendedLocalFileHeader(false)
                            compressionMethod = CompressionMethod.STORE
                        } else {
                            // 输出流不可回写本地头，用数据描述符在条目末尾写 CRC/尺寸
                            setWriteExtendedLocalFileHeader(true)
                            if (file.length() == 0L) {
                                compressionMethod = CompressionMethod.STORE
                            } else {
                                setCompressionLevel(level)
                            }
                        }
                        if (!password.isNullOrEmpty() && !file.isDirectory) {
                            setEncryptFiles(true)
                            encryptionMethod = EncryptionMethod.AES
                            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        }
                    }
                    out.putNextEntry(params)
                    if (!file.isDirectory) {
                        file.inputStream().use { input ->
                            val buf = ByteArray(64 * 1024)
                            var len: Int
                            while (input.read(buf).also { len = it } != -1) {
                                out.write(buf, 0, len)
                            }
                        }
                    }
                    out.closeEntry()
                    current++
                    onProgress(current, total)
                }
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            try { if (targetZip.exists()) targetZip.delete() } catch (_: Exception) {}
            Log.e(TAG, "压缩过程发生严重错误", t)
            Result.failure(t)
        }
    }

    /** 递归收集待压缩条目（含目录本身） */
    private fun collectEntries(file: File, entryName: String, out: MutableList<Pair<File, String>>) {
        out.add(file to entryName)
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                collectEntries(child, "$entryName/${child.name}", out)
            }
        }
    }
}
