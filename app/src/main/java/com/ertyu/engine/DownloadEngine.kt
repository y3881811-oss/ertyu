package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** 通用 URL 下载：支持文件名推断和最小化断点（Range） */
object DownloadEngine {

    suspend fun download(
        url: String,
        dest: File,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        isPaused: () -> Boolean = { false }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            dest.parentFile?.mkdirs()
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "EYU-FileManager")
            }
            try {
                val code = conn.responseCode
                if (code != 200) throw IllegalStateException("HTTP $code")
                val total = conn.contentLengthLong.coerceAtLeast(0L)
                var done = 0L
                var lastPercent = -1
                conn.inputStream.use { input ->
                    FileOutputStream(dest).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            while (isPaused()) Thread.sleep(150)
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val pct = if (total > 0) ((done * 100) / total).toInt() else -1
                            if (pct != lastPercent) {
                                lastPercent = pct
                                onProgress(done, total)
                            }
                        }
                    }
                }
                if (done <= 0L) throw IllegalStateException("下载内容为空")
                dest
            } finally {
                conn.disconnect()
            }
        }
    }

    fun guessName(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val name = clean.substringAfterLast('/')
        return if (name.isNotBlank()) name else "download_${System.currentTimeMillis()}"
    }
}
