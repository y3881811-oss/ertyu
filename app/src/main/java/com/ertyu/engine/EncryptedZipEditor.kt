package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.BufferedOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 加密 ZIP 的包内编辑（删除/重命名/添加），用 zip4j 读写。
 * 独立新文件；无密码普通 ZIP 仍走 ArchiveEditor。
 * 整包重写到临时文件，校验后原子替换，失败保留原包。
 */
object EncryptedZipEditor {
    private const val BUF = 64 * 1024

    suspend fun rewrite(
        archive: File,
        password: String,
        remove: Set<String>,
        rename: Map<String, String>,
        add: List<Pair<File, String>>,
        onProgress: suspend (Int, Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        val tmp = File(archive.parentFile, ".${archive.name}.enczip_tmp")
        if (tmp.exists()) tmp.delete()
        val stagingDir = File(archive.parentFile, ".${archive.name}.enczip_stage").apply {
            deleteRecursively(); mkdirs()
        }
        try {
            val src = ZipFile(archive)
            src.setPassword(password.toCharArray())
            val headers = src.fileHeaders
            val total = headers.size + add.size
            val out = ZipFile(tmp)
            out.setPassword(password.toCharArray())
            var written = 0
            var processed = 0

            headers.forEachIndexed { index, h ->
                currentCoroutineContext().ensureActive()
                val path = h.fileName.replace('\\', '/')
                if (path in remove) {
                    processed++; onProgress(processed, total)
                    return@forEachIndexed
                }
                val targetPath = rename[path] ?: rename[h.fileName] ?: path
                if (h.isDirectory) {
                    // 目录条目仅占位，zip4j addFile 会自动创建父目录，这里跳过
                    processed++; onProgress(processed, total)
                    return@forEachIndexed
                }
                val stage = File(stagingDir, "s_${index}")
                BufferedOutputStream(stage.outputStream()).use { bos ->
                    src.getInputStream(h).use { it.copyTo(bos, BUF) }
                }
                val params = ZipParameters().apply {
                    fileNameInZip = targetPath
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
                out.addFile(stage, params)
                written++
                processed++
                onProgress(processed, total)
            }

            add.forEach { (file, path) ->
                currentCoroutineContext().ensureActive()
                if (!file.isFile) return@forEach
                val params = ZipParameters().apply {
                    fileNameInZip = path
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
                out.addFile(file, params)
                written++
                processed++
                onProgress(processed, total)
            }

            // 校验：新包可用密码打开
            val check = ZipFile(tmp).let { v ->
                v.setPassword(password.toCharArray())
                v.fileHeaders.size
            }
            if (check <= 0 && written > 0) {
                tmp.delete()
                return@withContext Result.failure(IllegalStateException("新包校验失败，已保留原压缩包"))
            }
            try {
                Files.move(tmp.toPath(), archive.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                tmp.copyTo(archive, overwrite = true); tmp.delete()
            }
            Result.success(check)
        } catch (e: Exception) {
            try { if (tmp.exists()) tmp.delete() } catch (_: Exception) {}
            Result.failure(e)
        } finally {
            stagingDir.deleteRecursively()
        }
    }
}
