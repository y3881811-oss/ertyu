package com.ertyu.engine

import android.util.Log
import com.ertyu.model.ArchiveFormat
import com.github.junrar.Archive
import kotlinx.coroutines.Dispatchers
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
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorInputStream
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object ArchiveEngine {

    private const val TAG = "ArchiveEngine"
    private const val BUF_SIZE = 16 * 1024

    suspend fun extract(
        archiveFile: File,
        targetDir: File,
        password: String? = null,
        onPercent: (Int) -> Unit = {},
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val format = ArchiveFormat.detect(archiveFile.name)
                ?: throw IllegalArgumentException("不支持的格式: ${archiveFile.name}")
            if (!targetDir.exists()) targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath

            when (format) {
                ArchiveFormat.ZIP ->
                    return@withContext ZipEngine.extract(archiveFile, targetDir, password, onProgress)
                ArchiveFormat.TAR -> openTar(archiveFile, null).use { extractTar(it, targetDir, canonicalTarget, onProgress) }
                ArchiveFormat.TAR_GZ -> openTar(archiveFile, "gz").use { extractTar(it, targetDir, canonicalTarget, onProgress) }
                ArchiveFormat.TAR_BZ2 -> openTar(archiveFile, "bz2").use { extractTar(it, targetDir, canonicalTarget, onProgress) }
                ArchiveFormat.TAR_XZ -> openTar(archiveFile, "xz").use { extractTar(it, targetDir, canonicalTarget, onProgress) }
                ArchiveFormat.TAR_ZST -> openTar(archiveFile, "zst").use { extractTar(it, targetDir, canonicalTarget, onProgress) }
                ArchiveFormat.GZ -> extractSingleStream(
                    archiveFile, File(targetDir, archiveFile.name.removeSuffix(".gz")),
                    { GzipCompressorInputStream(it) }, onPercent, onProgress
                )
                ArchiveFormat.BZ2 -> extractSingleStream(
                    archiveFile, File(targetDir, archiveFile.name.removeSuffix(".bz2")),
                    { BZip2CompressorInputStream(it) }, onPercent, onProgress
                )
                ArchiveFormat.XZ -> extractSingleStream(
                    archiveFile, File(targetDir, archiveFile.name.removeSuffix(".xz")),
                    { XZCompressorInputStream(it) }, onPercent, onProgress
                )
                ArchiveFormat.ZST -> extractSingleStream(
                    archiveFile, File(targetDir, archiveFile.name.removeSuffix(".zst")),
                    { ZstdCompressorInputStream(it) }, onPercent, onProgress
                )
                ArchiveFormat.SEVEN_Z -> {
                    if (!password.isNullOrEmpty()) {
                        return@withContext Encrypted7zReader.extract(archiveFile, targetDir, password, onProgress)
                    }
                    extract7z(archiveFile, targetDir, canonicalTarget, onProgress)
                }
                ArchiveFormat.RAR -> extractRar(archiveFile, targetDir, canonicalTarget, onProgress)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.e(TAG, "解压崩溃: ${archiveFile.name}", t)
            Result.failure(t)
        }
    }

    suspend fun compress(
        sources: List<File>,
        targetFile: File,
        format: ArchiveFormat,
        password: String? = null,
        compressionLevel: Int = 5,
        onPercent: (Int) -> Unit = {},
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val entries = mutableListOf<Pair<File, String>>()
            sources.forEach { src -> collect(src, src.name, entries) }
            if (entries.isEmpty()) throw IllegalArgumentException("没有可压缩的内容")

            when (format) {
                ArchiveFormat.ZIP -> return@withContext ZipEngine.compress(sources, targetFile, password, compressionLevel, onProgress)
                ArchiveFormat.TAR -> compressTar(entries, targetFile, null, onProgress)
                ArchiveFormat.TAR_GZ -> compressTar(entries, targetFile, "gz", onProgress)
                ArchiveFormat.TAR_BZ2 -> compressTar(entries, targetFile, "bz2", onProgress)
                ArchiveFormat.TAR_XZ -> compressTar(entries, targetFile, "xz", onProgress)
                ArchiveFormat.TAR_ZST -> compressTar(entries, targetFile, "zst", onProgress)
                ArchiveFormat.SEVEN_Z -> {
                    if (!password.isNullOrEmpty()) {
                        // 加密 7z 走内置 7zz 组件
                        SevenZipCli.compress(sources, targetFile, password, compressionLevel, onPercent).getOrThrow()
                    } else {
                        compress7z(entries, targetFile, onProgress)
                    }
                }
                else -> throw IllegalArgumentException("不支持压缩为 ${format.label}")
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            // 失败时删除可能残留的 0b 目标文件，避免列表里出现空压缩包
            try { if (targetFile.exists() && targetFile.length() <= 0L) targetFile.delete() } catch (_: Exception) {}
            Log.e(TAG, "压缩崩溃", t)
            Result.failure(t)
        }
    }

    private fun compress7z(
        entries: List<Pair<File, String>>,
        target: File,
        onProgress: (Int, Int) -> Unit
    ) {
        SevenZOutputFile(target).use { out ->
            var current = 0
            for ((file, name) in entries) {
                val entryName = if (file.isDirectory) "$name/" else name
                val entry = SevenZArchiveEntry().apply { this.name = entryName; this.isDirectory = file.isDirectory; if (file.isFile) this.size = file.length() }
                out.putArchiveEntry(entry)
                if (file.isFile) {
                    BufferedInputStream(file.inputStream()).use { input ->
                        val buf = ByteArray(BUF_SIZE); var len: Int
                        while (input.read(buf).also { len = it } != -1) { out.write(buf, 0, len) }
                    }
                }
                out.closeArchiveEntry(); current++; onProgress(current, entries.size)
            }
        }
    }

    private fun compressTar(entries: List<Pair<File, String>>, target: File, compressor: String?, onProgress: (Int, Int) -> Unit) {
        val base: OutputStream = BufferedOutputStream(target.outputStream())
        val out: OutputStream = when (compressor) { 
            null -> base
            "gz" -> GzipCompressorOutputStream(base)
            "bz2" -> BZip2CompressorOutputStream(base)
            "xz" -> XZCompressorOutputStream(base)
            "zst" -> ZstdCompressorOutputStream(base)
            else -> throw IllegalArgumentException("未知压缩器") 
        }

        TarArchiveOutputStream(out).use { tar ->
            tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX)
            var current = 0
            for ((file, name) in entries) {
                val entryName = if (file.isDirectory) "$name/" else name
                tar.putArchiveEntry(TarArchiveEntry(file, entryName))
                if (file.isFile) { BufferedInputStream(file.inputStream()).use { it.copyTo(tar, BUF_SIZE) } }
                tar.closeArchiveEntry(); current++; onProgress(current, entries.size)
            }
        }
    }

    private fun collect(file: File, entryName: String, out: MutableList<Pair<File, String>>) {
        if (file.isDirectory) { out.add(file to entryName); file.listFiles()?.forEach { collect(it, "$entryName/${it.name}", out) } }
        else { out.add(file to entryName) }
    }

    private fun openTar(archiveFile: File, compressor: String?): TarArchiveInputStream {
        val base: InputStream = BufferedInputStream(archiveFile.inputStream())
        val decompressed: InputStream = when (compressor) { null -> base; "gz" -> GzipCompressorInputStream(base); "bz2" -> BZip2CompressorInputStream(base); "xz" -> XZCompressorInputStream(base); "zst" -> ZstdCompressorInputStream(base); else -> throw IllegalArgumentException("未知压缩器") }
        return TarArchiveInputStream(decompressed)
    }

    private fun extractTar(tar: TarArchiveInputStream, targetDir: File, canonicalTarget: String, onProgress: (Int, Int) -> Unit) {
        onProgress(0, -1); var current = 0; var entry = tar.nextEntry
        while (entry != null) {
            val outFile = File(targetDir, entry.name)
            if (!outFile.canonicalPath.startsWith(canonicalTarget)) throw SecurityException("非法路径")
            if (entry.isDirectory) outFile.mkdirs() else { outFile.parentFile?.mkdirs(); BufferedOutputStream(outFile.outputStream()).use { tar.copyTo(it, BUF_SIZE) } }
            current++; onProgress(current, -1); entry = tar.nextEntry
        }
    }

    /** 单文件流（GZ/BZ2/XZ/ZST）解压：按已读取的压缩字节比例汇报百分比 */
    private fun extractSingleStream(
        archiveFile: File,
        outFile: File,
        open: (InputStream) -> InputStream,
        onPercent: (Int) -> Unit,
        onProgress: (Int, Int) -> Unit
    ) {
        outFile.parentFile?.mkdirs()
        val totalCompressed = archiveFile.length().coerceAtLeast(1L)
        val raw = CountingInputStream(BufferedInputStream(archiveFile.inputStream()))
        var lastPercent = -1
        onProgress(0, 1)
        open(raw).use { input ->
            BufferedOutputStream(outFile.outputStream()).use { out ->
                val buf = ByteArray(BUF_SIZE)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    val p = ((raw.count * 100) / totalCompressed).toInt().coerceIn(0, 100)
                    if (p != lastPercent) {
                        lastPercent = p
                        onPercent(p)
                    }
                }
            }
        }
        onPercent(100)
        onProgress(1, 1)
    }

    private fun extract7z(archiveFile: File, targetDir: File, canonicalTarget: String, onProgress: (Int, Int) -> Unit) {
        SevenZFile.builder().setFile(archiveFile).get().use { sz ->
            onProgress(0, -1); var current = 0; val buf = ByteArray(BUF_SIZE); var entry = sz.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalTarget)) throw SecurityException("非法路径")
                if (entry.isDirectory) outFile.mkdirs() else { outFile.parentFile?.mkdirs(); BufferedOutputStream(outFile.outputStream()).use { out -> while (true) { val n = sz.read(buf); if (n < 0) break; out.write(buf, 0, n) } } }
                current++; onProgress(current, -1); entry = sz.nextEntry
            }
        }
    }

    private class CountingInputStream(private val inner: InputStream) : InputStream() {
        var count: Long = 0L
            private set
        override fun read(): Int {
            val b = inner.read()
            if (b >= 0) count++
            return b
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = inner.read(b, off, len)
            if (n > 0) count += n
            return n
        }
        override fun close() = inner.close()
    }

    /** 逐条目解压 RAR，每处理完一个条目回调一次进度 */
    private fun extractRar(
        archiveFile: File,
        targetDir: File,
        canonicalTarget: String,
        onProgress: (Int, Int) -> Unit
    ) {
        if (!targetDir.canonicalPath.startsWith(canonicalTarget)) throw SecurityException("非法目标路径")
        if (!targetDir.exists()) targetDir.mkdirs()
        val archive = Archive(archiveFile)
        try {
            val headers = archive.fileHeaders
            val total = headers.size
            onProgress(0, total)
            var current = 0
            for (fh in headers) {
                val outFile = File(targetDir, fh.fileName)
                if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
                    throw SecurityException("非法路径: ${fh.fileName}")
                }
                if (fh.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out -> archive.extractFile(fh, out) }
                }
                current++
                onProgress(current, total)
            }
        } finally {
            try { archive.close() } catch (_: Exception) {}
        }
    }
}
