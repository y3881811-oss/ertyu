package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.BufferedOutputStream
import java.io.File

/**
 * 带密码的 7z 解压（commons-compress 的 SevenZFile 支持 AES 加密读取）。
 * 独立新文件，不改老 ArchiveEngine 的无密码路径。
 */
object Encrypted7zReader {
    private const val BUF = 16 * 1024

    suspend fun extract(
        archive: File,
        targetDir: File,
        password: String?,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var sz: SevenZFile? = null
        try {
            if (!targetDir.exists()) targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath
            sz = try {
                val b = SevenZFile.builder().setFile(archive)
                if (!password.isNullOrEmpty()) b.setPassword(password.toCharArray())
                b.get()
            } catch (e: Exception) {
                // 加密包缺密码或密码错误都要求用户输密码
                if (isEncryptedError(e)) throw IllegalStateException("PASSWORD_REQUIRED")
                throw e
            }
            onProgress(0, -1)
            var current = 0
            val buf = ByteArray(BUF)
            while (true) {
                currentCoroutineContext().ensureActive()
                val entry = sz.nextEntry ?: break
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
                    throw SecurityException("非法路径")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    val out = BufferedOutputStream(outFile.outputStream())
                    try {
                        while (true) {
                            val n = sz.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                        }
                    } finally {
                        try { out.close() } catch (_: Exception) {}
                    }
                }
                current++
                onProgress(current, -1)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            try { sz?.close() } catch (_: Exception) {}
        }
    }

    private fun isEncryptedError(t: Throwable): Boolean {
        var e: Throwable? = t
        while (e != null) {
            val m = e.message.orEmpty()
            if (m.contains("password", ignoreCase = true) ||
                m.contains("encrypted", ignoreCase = true) ||
                m.contains("Password", ignoreCase = true)
            ) return true
            e = e.cause
        }
        return false
    }
}
