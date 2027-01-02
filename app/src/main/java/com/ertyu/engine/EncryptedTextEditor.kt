package com.ertyu.engine

import com.ertyu.model.ArchiveFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile as Zip4jFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 加密压缩包（ZIP / 7z）内文本文件直接编辑（独立新文件，不改 ZipTextEditor）。
 * 读取与写回均带密码；写回整包重写到临时文件，校验通过后再原子替换，失败保留原包。
 * 7z 重写后不加密（与 ArchiveRewriter 行为一致，属预期）。
 * 条目文本判定复用 ZipTextEditor.isTextEntry。
 */
object EncryptedTextEditor {
    private const val BUF = 64 * 1024
    private const val PASSWORD_REQUIRED = "PASSWORD_REQUIRED"

    fun supports(archive: File): Boolean = when (ArchiveFormat.detect(archive.name)) {
        ArchiveFormat.ZIP, ArchiveFormat.SEVEN_Z -> archive.isFile
        else -> false
    }

    fun isTextEntry(name: String): Boolean = ZipTextEditor.isTextEntry(name)

    /** 读取条目文本，密码错误/缺失返回 PASSWORD_REQUIRED 让 UI 弹密码框 */
    fun readText(archive: File, entryPath: String, password: String?): Result<String> = try {
        val bytes = when (ArchiveFormat.detect(archive.name)) {
            ArchiveFormat.ZIP -> readZip(archive, entryPath, password)
            ArchiveFormat.SEVEN_Z -> read7z(archive, entryPath, password)
            else -> throw IllegalArgumentException("该格式不支持加密文本编辑")
        }
        if (bytes == null) {
            Result.failure(IllegalStateException("包内找不到条目：$entryPath"))
        } else if (bytes.size > TextCodec.MAX_READ_BYTES) {
            Result.failure(IllegalStateException("条目过大（超过 8MB），无法用文本编辑器打开"))
        } else {
            Result.success(String(bytes, StandardCharsets.UTF_8))
        }
    } catch (e: Exception) {
        Result.failure(normalize(e))
    }

    /** 写回条目文本，整包重写 + 校验 + 原子替换 */
    suspend fun writeText(archive: File, entryPath: String, text: String, password: String?): Result<Int> =
        withContext(Dispatchers.IO) {
            if (password.isNullOrEmpty()) {
                return@withContext Result.failure(IllegalStateException(PASSWORD_REQUIRED))
            }
            val tmp = File(archive.parentFile, ".${archive.name}.textenc_tmp")
            if (tmp.exists()) tmp.delete()
            val staging = File(archive.parentFile, ".${archive.name}.textenc_stage").apply {
                deleteRecursively(); mkdirs()
            }
            try {
                val written = when (ArchiveFormat.detect(archive.name)) {
                    ArchiveFormat.ZIP -> writeZip(archive, tmp, staging, entryPath, text, password)
                    ArchiveFormat.SEVEN_Z -> write7z(archive, tmp, entryPath, text, password)
                    else -> throw IllegalArgumentException("该格式不支持加密文本编辑")
                }
                Result.success(written)
            } catch (e: Exception) {
                try { if (tmp.exists()) tmp.delete() } catch (_: Exception) {}
                Result.failure(normalize(e))
            } finally {
                staging.deleteRecursively()
            }
        }

    // ---------- ZIP（zip4j AES 读写） ----------

    private fun readZip(archive: File, entryPath: String, password: String?): ByteArray? {
        val zip = Zip4jFile(archive)
        if (!password.isNullOrEmpty()) zip.setPassword(password.toCharArray())
        return zip.use { z ->
            val headers = try {
                z.fileHeaders
            } catch (e: Exception) {
                throw normalize(e)
            }
            val h = headers.firstOrNull { it.fileName.replace('\\', '/') == entryPath }
                ?: return@use null
            val bos = ByteArrayOutputStream()
            BufferedInputStream(z.getInputStream(h)).use { it.copyTo(bos, BUF) }
            bos.toByteArray()
        }
    }

    private suspend fun writeZip(
        archive: File, tmp: File, staging: File, entryPath: String, text: String, password: String
    ): Int {
        val src = Zip4jFile(archive)
        src.setPassword(password.toCharArray())
        val out = Zip4jFile(tmp)
        out.setPassword(password.toCharArray())
        val newBytes = text.toByteArray(StandardCharsets.UTF_8)
        var written = 0
        var replaced = false
        val headers = try {
            src.fileHeaders
        } catch (e: Exception) {
            throw normalize(e)
        }
        headers.forEachIndexed { index, h ->
            currentCoroutineContext().ensureActive()
            val path = h.fileName.replace('\\', '/')
            if (h.isDirectory) return@forEachIndexed
            val bytes = if (path == entryPath) {
                replaced = true
                newBytes
            } else {
                val bos = ByteArrayOutputStream()
                BufferedInputStream(src.getInputStream(h)).use { it.copyTo(bos, BUF) }
                bos.toByteArray()
            }
            val stage = File(staging, "s_$index")
            BufferedOutputStream(stage.outputStream()).use { it.write(bytes) }
            val params = ZipParameters().apply {
                fileNameInZip = path
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.AES
                aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
            }
            out.addFile(stage, params)
            written++
        }
        if (!replaced) throw IllegalStateException("包内找不到条目：$entryPath")
        // 校验：新包可用密码打开
        Zip4jFile(tmp).use { v ->
            v.setPassword(password.toCharArray())
            if (v.fileHeaders.isEmpty()) throw IllegalStateException("新包校验失败，已保留原压缩包")
        }
        try {
            Files.move(tmp.toPath(), archive.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            tmp.copyTo(archive, overwrite = true)
            tmp.delete()
        }
        return written
    }

    // ---------- 7z（commons-compress 带密码读，重写为不加密包） ----------

    private fun read7z(archive: File, entryPath: String, password: String?): ByteArray? {
        var sz: SevenZFile? = null
        try {
            sz = open7z(archive, password)
            while (true) {
                val e = sz.nextEntry ?: break
                if (e.isDirectory || e.name != entryPath) continue
                val bos = ByteArrayOutputStream()
                val buf = ByteArray(BUF)
                while (true) {
                    val n = sz.read(buf)
                    if (n < 0) break
                    bos.write(buf, 0, n)
                }
                return bos.toByteArray()
            }
            return null
        } finally {
            try { sz?.close() } catch (_: Exception) {}
        }
    }

    private suspend fun write7z(
        archive: File, tmp: File, entryPath: String, text: String, password: String
    ): Int {
        val newBytes = text.toByteArray(StandardCharsets.UTF_8)
        var written = 0
        var replaced = false
        SevenZOutputFile(tmp).use { out ->
            var sz: SevenZFile? = null
            try {
                sz = open7z(archive, password)
                val buf = ByteArray(BUF)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val e = sz.nextEntry ?: break
                    val target = e.name
                    val oe = SevenZArchiveEntry().apply {
                        name = target
                        isDirectory = e.isDirectory
                        if (!e.isDirectory) size = e.size
                    }
                    out.putArchiveEntry(oe)
                    if (!e.isDirectory) {
                        if (target == entryPath) {
                            out.write(newBytes)
                            replaced = true
                        } else {
                            while (true) {
                                val n = sz.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                            }
                        }
                    }
                    out.closeArchiveEntry()
                    written++
                }
            } finally {
                try { sz?.close() } catch (_: Exception) {}
            }
        }
        if (!replaced) throw IllegalStateException("包内找不到条目：$entryPath")
        // 校验：新包可读（不加密）
        SevenZFile.builder().setFile(tmp).get().use { v ->
            var n = 0
            while (v.nextEntry != null) n++
            if (n <= 0) throw IllegalStateException("新包校验失败，已保留原压缩包")
        }
        try {
            Files.move(tmp.toPath(), archive.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            tmp.copyTo(archive, overwrite = true)
            tmp.delete()
        }
        return written
    }

    private fun open7z(archive: File, password: String?): SevenZFile = try {
        SevenZFile.builder().setFile(archive).apply {
            if (!password.isNullOrEmpty()) setPassword(password.toCharArray())
        }.get()
    } catch (e: Exception) {
        throw normalize(e)
    }

    private fun normalize(e: Throwable): Throwable {
        var cur: Throwable? = e
        while (cur != null) {
            val m = cur.message.orEmpty()
            if (m.contains("password", ignoreCase = true) ||
                m.contains("encrypted", ignoreCase = true)
            ) return IllegalStateException(PASSWORD_REQUIRED)
            cur = cur.cause
        }
        return e
    }
}
