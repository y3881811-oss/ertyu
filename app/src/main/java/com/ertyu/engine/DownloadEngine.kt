package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 通用 URL 下载：支持文件名推断、可选多线程分片（Range）、断点续传与暂停。
 * threads=1 走单线程；>1 且服务器支持 Range、文件够大时走多线程分片。
 * 分片各自留 .dlpart.N，失败后重试可续传；合并校验通过后才落到目标文件。
 * 分片前缀与 UpdateDownloader 的 .part.N 不同，互不干扰。
 */
object DownloadEngine {
    private const val CONNECT_TIMEOUT = 15000
    private const val READ_TIMEOUT = 30000
    private const val UA = "EYU-FileManager"
    private const val MIN_MULTI_BYTES = 2L * 1024 * 1024
    private const val MAX_RETRY = 3

    suspend fun download(
        url: String,
        dest: File,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        isPaused: () -> Boolean = { false },
        threads: Int = 1
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            dest.parentFile?.mkdirs()
            val p = probe(url)
            val useMulti = threads > 1 && p.rangeOk && p.total >= MIN_MULTI_BYTES
            if (useMulti) {
                try {
                    multiDownload(url, dest, p.total, threads, onProgress, isPaused)
                } catch (e: Exception) {
                    // 分片不可用（服务器中途忽略 Range 等）→ 清分片退回单线程
                    cleanParts(dest, threads)
                    singleDownload(url, dest, p.total, onProgress, isPaused)
                }
            } else {
                singleDownload(url, dest, if (p.rangeOk) p.total else -1L, onProgress, isPaused)
            }
            dest
        }
    }

    // ---------------- 探测 ----------------

    private data class Probe(val total: Long, val rangeOk: Boolean)

    private fun open(url: String, range: String?): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT
            readTimeout = READ_TIMEOUT
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            if (range != null) setRequestProperty("Range", range)
        }

    private fun probe(url: String): Probe {
        val conn = open(url, "bytes=0-0")
        return try {
            val code = conn.responseCode
            if (code == 206) {
                val total = conn.getHeaderField("Content-Range")
                    ?.substringAfterLast('/')?.trim()?.toLongOrNull() ?: -1L
                Probe(total, total > 0)
            } else {
                Probe(conn.contentLengthLong.coerceAtLeast(0L), false)
            }
        } catch (_: Exception) {
            Probe(-1L, false)
        } finally {
            try { conn.disconnect() } catch (_: Exception) {}
        }
    }

    // ---------------- 多线程 ----------------

    private suspend fun multiDownload(
        url: String,
        dest: File,
        total: Long,
        requestedThreads: Int,
        onProgress: (Long, Long) -> Unit,
        isPaused: () -> Boolean
    ) {
        // 每段至少 1 字节，避免线程数超过文件大小时出现空段
        val n = minOf(requestedThreads.toLong(), total).toInt().coerceAtLeast(1)
        val segLen = (total + n - 1) / n
        val sizes = LongArray(n)
        var lastPercent = -1

        fun report() {
            val done = sizes.sum().coerceAtMost(total)
            val percent = ((done * 100) / total).toInt().coerceIn(0, 100)
            if (percent != lastPercent) {
                lastPercent = percent
                onProgress(done, total)
            }
        }

        coroutineScope {
            (0 until n).map { i ->
                async(Dispatchers.IO) {
                    val start = i.toLong() * segLen
                    val end = minOf(total - 1, start + segLen - 1)
                    if (start > end) return@async
                    val segFile = File(dest.parentFile, "${dest.name}.dlpart.$i")
                    val want = end - start + 1
                    if (segFile.isFile && segFile.length() > want) segFile.delete()
                    sizes[i] = if (segFile.isFile) segFile.length().coerceAtMost(want) else 0L
                    report()

                    var attempt = 0
                    while (true) {
                        val have = if (segFile.isFile) segFile.length() else 0L
                        if (have >= want) break
                        val from = start + have
                        try {
                            while (isPaused()) Thread.sleep(150)
                            val conn = open(url, "bytes=$from-$end")
                            val code = conn.responseCode
                            if (code != 206) {
                                conn.disconnect()
                                throw IllegalStateException("分片请求返回 $code")
                            }
                            conn.inputStream.use { input ->
                                FileOutputStream(segFile, true).use { out ->
                                    val buf = ByteArray(64 * 1024)
                                    while (true) {
                                        while (isPaused()) Thread.sleep(150)
                                        val len = input.read(buf)
                                        if (len < 0) break
                                        out.write(buf, 0, len)
                                        sizes[i] = segFile.length().coerceAtMost(want)
                                        report()
                                    }
                                }
                            }
                            conn.disconnect()
                        } catch (e: Exception) {
                            attempt++
                            if (attempt >= MAX_RETRY) throw e
                            delay(800L * attempt)
                        }
                    }
                }
            }.awaitAll()
        }

        // 合并分片
        val merged = File(dest.parentFile, dest.name + ".dlmerge")
        if (merged.exists()) merged.delete()
        FileOutputStream(merged).use { out ->
            val buf = ByteArray(256 * 1024)
            for (i in 0 until n) {
                val segFile = File(dest.parentFile, "${dest.name}.dlpart.$i")
                if (!segFile.isFile) continue
                segFile.inputStream().use { input ->
                    while (true) {
                        val len = input.read(buf)
                        if (len < 0) break
                        out.write(buf, 0, len)
                    }
                }
            }
        }
        if (merged.length() != total) {
            merged.delete()
            throw IllegalStateException("下载不完整（${merged.length()}/$total）")
        }
        cleanParts(dest, n)
        finish(merged, dest)
        onProgress(total, total)
    }

    private fun cleanParts(dest: File, threads: Int) {
        val n = threads.coerceAtLeast(1)
        for (i in 0 until n) File(dest.parentFile, "${dest.name}.dlpart.$i").delete()
        File(dest.parentFile, dest.name + ".dlmerge").delete()
    }

    // ---------------- 单线程 ----------------

    private fun singleDownload(
        url: String,
        dest: File,
        probedTotal: Long,
        onProgress: (Long, Long) -> Unit,
        isPaused: () -> Boolean
    ) {
        val part = File(dest.parentFile, dest.name + ".dlpart")
        var existing = if (part.isFile) part.length() else 0L
        if (probedTotal > 0 && existing > probedTotal) {
            part.delete(); existing = 0L
        }
        val conn = open(url, if (existing > 0) "bytes=$existing-" else null)
        try {
            val code = conn.responseCode
            if (code != 200 && code != 206) throw IllegalStateException("下载失败：HTTP $code")
            var total = conn.contentLengthLong.coerceAtLeast(0L)
            val resumed = code == 206 && existing > 0
            if (!resumed) existing = 0L
            if (total > 0) total += existing
            var done = existing
            var lastPercent = -1
            conn.inputStream.use { input ->
                FileOutputStream(part, resumed).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        while (isPaused()) Thread.sleep(150)
                        val len = input.read(buf)
                        if (len < 0) break
                        out.write(buf, 0, len)
                        done += len
                        val percent = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else -1
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(done.coerceAtMost(total), total)
                        }
                    }
                }
            }
            if (part.length() <= 0L) throw IllegalStateException("下载内容为空")
            if (total > 0 && part.length() < total) {
                throw IllegalStateException("下载不完整（${part.length()}/$total），可重试继续")
            }
            finish(part, dest)
            onProgress(dest.length(), if (total > 0) total else dest.length())
        } finally {
            try { conn.disconnect() } catch (_: Exception) {}
        }
    }

    private fun finish(part: File, dest: File) {
        if (dest.exists()) dest.delete()
        if (!part.renameTo(dest)) {
            part.copyTo(dest, overwrite = true)
            part.delete()
        }
    }

    fun guessName(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val name = clean.substringAfterLast('/')
        return if (name.isNotBlank()) name else "download_${System.currentTimeMillis()}"
    }
}
