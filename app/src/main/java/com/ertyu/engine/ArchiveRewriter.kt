package com.ertyu.engine

import com.ertyu.model.ArchiveFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorInputStream
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 包内编辑统一入口（独立新文件）：ZIP / 7z / TAR 系的删除、重命名、添加。
 * 整包重写到临时文件，校验通过后再原子替换，失败不破坏原包。
 * RAR 只解压不写入，不在支持范围。
 */
object ArchiveRewriter {
    private const val BUF = 64 * 1024

    fun supports(file: File): Boolean = when (ArchiveFormat.detect(file.name)) {
        ArchiveFormat.ZIP, ArchiveFormat.SEVEN_Z,
        ArchiveFormat.TAR, ArchiveFormat.TAR_GZ,
        ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ, ArchiveFormat.TAR_ZST -> true
        else -> false
    }

    suspend fun rewrite(
        archive: File,
        remove: Set<String> = emptySet(),
        rename: Map<String, String> = emptyMap(),
        add: List<Pair<File, String>> = emptyList(),
        password: String? = null,
        onProgress: suspend (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!supports(archive)) {
            return@withContext Result.failure(IllegalArgumentException("该格式不支持包内编辑"))
        }
        if (!archive.isFile) {
            return@withContext Result.failure(IllegalArgumentException("压缩包不存在"))
        }
        val format = ArchiveFormat.detect(archive.name)
            ?: return@withContext Result.failure(IllegalArgumentException("无法识别压缩格式"))

        val tmp = File(archive.parentFile, ".${archive.name}.rewriter_tmp")
        if (tmp.exists()) tmp.delete()

        try {
            val written = when (format) {
                ArchiveFormat.ZIP -> {
                    // 两个 ZIP 编辑器都自行校验并原子替换原包，直接返回结果
                    if (!password.isNullOrEmpty()) {
                        return@withContext EncryptedZipEditor.rewrite(archive, password, remove, rename, add, onProgress)
                    }
                    return@withContext ArchiveEditor.rewrite(archive, remove, rename, add, onProgress)
                }
                ArchiveFormat.SEVEN_Z -> rewrite7z(archive, tmp, remove, rename, add, password, onProgress)
                ArchiveFormat.TAR -> rewriteTar(archive, tmp, null, remove, rename, add, onProgress)
                ArchiveFormat.TAR_GZ -> rewriteTar(archive, tmp, "gz", remove, rename, add, onProgress)
                ArchiveFormat.TAR_BZ2 -> rewriteTar(archive, tmp, "bz2", remove, rename, add, onProgress)
                ArchiveFormat.TAR_XZ -> rewriteTar(archive, tmp, "xz", remove, rename, add, onProgress)
                ArchiveFormat.TAR_ZST -> rewriteTar(archive, tmp, "zst", remove, rename, add, onProgress)
                else -> return@withContext Result.failure(IllegalArgumentException("该格式不支持包内编辑"))
            }

            val check = verify(tmp, format)
            if (check <= 0 && written > 0) {
                tmp.delete()
                return@withContext Result.failure(IllegalStateException("新包校验失败，已保留原压缩包"))
            }

            try {
                Files.move(
                    tmp.toPath(), archive.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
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

    /** 目录条目重命名时同步替换其子条目的路径前缀 */
    private fun mapped(name: String, remove: Set<String>, rename: Map<String, String>): String? {
        if (name in remove) return null
        rename[name]?.let { exact ->
            return if (name.endsWith("/") && !exact.endsWith("/")) "$exact/" else exact
        }
        for ((old, new) in rename) {
            if (old.endsWith("/") && name.startsWith(old)) {
                val prefix = if (new.endsWith("/")) new else "$new/"
                return prefix + name.removePrefix(old)
            }
        }
        return name
    }

    private suspend fun rewrite7z(
        archive: File,
        tmp: File,
        remove: Set<String>,
        rename: Map<String, String>,
        add: List<Pair<File, String>>,
        password: String?,
        onProgress: suspend (Int, Int) -> Unit
    ): Int {
        fun open() = SevenZFile.builder().setFile(archive).apply {
            if (!password.isNullOrEmpty()) setPassword(password.toCharArray())
        }.get()
        val total = open().use { sz ->
            var n = 0
            while (sz.nextEntry != null) n++
            n
        } + add.size

        var written = 0
        var processed = 0
        SevenZOutputFile(tmp).use { out ->
            open().use { sz ->
                var entry = sz.nextEntry
                val buf = ByteArray(BUF)
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    val target = mapped(entry.name, remove, rename)
                    if (target != null) {
                        val oe = SevenZArchiveEntry().apply {
                            name = target
                            isDirectory = entry.isDirectory
                            if (!entry.isDirectory) size = entry.size
                        }
                        out.putArchiveEntry(oe)
                        if (!entry.isDirectory) {
                            while (true) {
                                val n = sz.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                            }
                        }
                        out.closeArchiveEntry()
                        written++
                    }
                    processed++
                    onProgress(processed, total)
                    entry = sz.nextEntry
                }
            }
            add.forEach { (file, path) ->
                currentCoroutineContext().ensureActive()
                if (!file.isFile) return@forEach
                val oe = SevenZArchiveEntry().apply {
                    name = path
                    isDirectory = false
                    size = file.length()
                }
                out.putArchiveEntry(oe)
                BufferedInputStream(file.inputStream()).use { input ->
                    val buf = ByteArray(BUF)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
                out.closeArchiveEntry()
                written++
                processed++
                onProgress(processed, total)
            }
        }
        return written
    }

    private suspend fun rewriteTar(
        archive: File,
        tmp: File,
        compressor: String?,
        remove: Set<String>,
        rename: Map<String, String>,
        add: List<Pair<File, String>>,
        onProgress: suspend (Int, Int) -> Unit
    ): Int {
        val total = openTarInput(archive, compressor).use { t ->
            var n = 0
            while (t.nextEntry != null) n++
            n
        } + add.size

        var written = 0
        var processed = 0
        val base = BufferedOutputStream(tmp.outputStream())
        val sink: OutputStream = when (compressor) {
            null -> base
            "gz" -> GzipCompressorOutputStream(base)
            "bz2" -> BZip2CompressorOutputStream(base)
            "xz" -> XZCompressorOutputStream(base)
            "zst" -> ZstdCompressorOutputStream(base)
            else -> throw IllegalArgumentException("未知压缩器")
        }
        TarArchiveOutputStream(sink).use { tar ->
            tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX)
            openTarInput(archive, compressor).use { input ->
                var entry = input.nextEntry
                val buf = ByteArray(BUF)
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    val target = mapped(entry.name, remove, rename)
                    if (target != null) {
                        val te = TarArchiveEntry(target).apply {
                            size = if (entry.isDirectory) 0L else entry.size.coerceAtLeast(0L)
                        }
                        tar.putArchiveEntry(te)
                        if (!entry.isDirectory) {
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                tar.write(buf, 0, n)
                            }
                        }
                        tar.closeArchiveEntry()
                        written++
                    }
                    processed++
                    onProgress(processed, total)
                    entry = input.nextEntry
                }
            }
            add.forEach { (file, path) ->
                currentCoroutineContext().ensureActive()
                if (!file.isFile) return@forEach
                tar.putArchiveEntry(TarArchiveEntry(file, path))
                BufferedInputStream(file.inputStream()).use { it.copyTo(tar, BUF) }
                tar.closeArchiveEntry()
                written++
                processed++
                onProgress(processed, total)
            }
        }
        return written
    }

    private fun openTarInput(file: File, compressor: String?): TarArchiveInputStream {
        val base: InputStream = BufferedInputStream(file.inputStream())
        val src: InputStream = when (compressor) {
            null -> base
            "gz" -> GzipCompressorInputStream(base)
            "bz2" -> BZip2CompressorInputStream(base)
            "xz" -> XZCompressorInputStream(base)
            "zst" -> ZstdCompressorInputStream(base)
            else -> throw IllegalArgumentException("未知压缩器")
        }
        return TarArchiveInputStream(src)
    }

    private fun verify(tmp: File, format: ArchiveFormat): Int = when (format) {
        ArchiveFormat.ZIP -> java.util.zip.ZipFile(tmp).use { it.size() }
        ArchiveFormat.SEVEN_Z ->
            SevenZFile.builder().setFile(tmp).get().use { sz ->
                var n = 0
                while (sz.nextEntry != null) n++
                n
            }
        ArchiveFormat.TAR -> countTar(tmp, null)
        ArchiveFormat.TAR_GZ -> countTar(tmp, "gz")
        ArchiveFormat.TAR_BZ2 -> countTar(tmp, "bz2")
        ArchiveFormat.TAR_XZ -> countTar(tmp, "xz")
        ArchiveFormat.TAR_ZST -> countTar(tmp, "zst")
        else -> 0
    }

    private fun countTar(file: File, compressor: String?): Int =
        openTarInput(file, compressor).use { t ->
            var n = 0
            while (t.nextEntry != null) n++
            n
        }
}
