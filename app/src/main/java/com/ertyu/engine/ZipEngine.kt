package com.ertyu.engine

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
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

            val zip = ZipFile(targetZip)
            // zip4j 2.x 的密码设置在 ZipFile 上，而不是 ZipParameters
            if (!password.isNullOrEmpty()) zip.setPassword(password.toCharArray())

            fun makeParams(): ZipParameters = ZipParameters().apply {
                setCompressionLevel(
                    when {
                        compressionLevel >= 8 -> CompressionLevel.MAXIMUM
                        compressionLevel <= 3 -> CompressionLevel.FASTEST
                        else -> CompressionLevel.NORMAL
                    }
                )
                if (!password.isNullOrEmpty()) {
                    setEncryptFiles(true)
                    setEncryptionMethod(EncryptionMethod.AES)
                    setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256)
                }
            }

            // 统计总条目数用于进度（含目录本身与所有子文件/子目录）
            val total = sources.sumOf { if (it.isDirectory) countEntries(it) else 1 }
            onProgress(0, total)

            var current = 0
            sources.forEach { src ->
                if (!src.exists()) return@forEach
                if (src.isDirectory) {
                    // 用 zip4j 的 addFolder 递归添加整个目录，保留内部结构与空目录，
                    // 避免手动拼 fileNameInZip 路径导致“只有文件夹没有内容”。
                    zip.addFolder(src, makeParams())
                    current += countEntries(src)
                } else {
                    val params = makeParams()
                    params.fileNameInZip = src.name
                    zip.addFile(src, params)
                    current += 1
                }
                onProgress(current.coerceAtMost(total), total)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.e(TAG, "压缩过程发生严重错误", t)
            Result.failure(t)
        }
    }

    /** 统计一个目录下（含自身）的文件+目录条目数，用于进度显示 */
    private fun countEntries(dir: File): Int {
        var n = 0
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val f = stack.removeLast()
            n++
            if (f.isDirectory) f.listFiles()?.let { stack.addAll(it) }
        }
        return n
    }
}