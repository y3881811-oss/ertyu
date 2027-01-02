package com.ertyu.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * 极简本地 HTTP 文件服务（独立新文件），供 DLNA 投屏时电视拉流。
 * 只提供 GET/HEAD，支持 Range（电视播放视频必须）。
 */
class LocalMediaServer(private val rootDir: File) {
    private var serverSocket: ServerSocket? = null
    @Volatile private var running = false
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    var port: Int = 0
        private set

    fun start(): Boolean {
        return try {
            val ss = ServerSocket(0)
            serverSocket = ss
            port = ss.localPort
            running = true
            scope.launch {
                while (running) {
                    val socket = try {
                        ss.accept()
                    } catch (_: Exception) {
                        if (running) null else break
                    } ?: continue
                    launch {
                        try {
                            handle(socket)
                        } catch (_: Exception) {
                        } finally {
                            try { socket.close() } catch (_: Exception) {}
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        running = false
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        scope.cancel()
    }

    fun urlFor(file: File): String {
        val name = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20")
        return "http://${WebShareServer.getLocalIpAddress()}:$port/media/$name"
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 15000
        val input = BufferedInputStream(socket.getInputStream())
        val output = socket.getOutputStream()
        val requestLine = readLine(input) ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0].uppercase()
        val rawPath = parts[1].substringBefore('?')

        var rangeStart = -1L
        var rangeEnd = -1L
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            if (line.startsWith("Range:", true)) {
                val m = Regex("bytes=(\\d*)-(\\d*)").find(line.substringAfter(':'))
                if (m != null) {
                    rangeStart = m.groupValues[1].toLongOrNull() ?: -1L
                    rangeEnd = m.groupValues[2].toLongOrNull() ?: -1L
                }
            }
        }
        if (method != "GET" && method != "HEAD") {
            output.write("HTTP/1.1 405 Method Not Allowed\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
        }
        if (!rawPath.startsWith("/media/")) {
            output.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
        }
        val name = URLDecoder.decode(rawPath.removePrefix("/media/"), "UTF-8")
        val file = File(rootDir, name)
        if (!file.isFile || !file.canonicalPath.startsWith(rootDir.canonicalPath)) {
            output.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
        }

        val total = file.length()
        val mime = mimeOf(file.name)
        if (rangeStart in 0 until total) {
            val end = if (rangeEnd in rangeStart until total) rangeEnd else total - 1
            val length = end - rangeStart + 1
            val head = "HTTP/1.1 206 Partial Content\r\n" +
                "Content-Type: $mime\r\n" +
                "Content-Length: $length\r\n" +
                "Content-Range: bytes $rangeStart-$end/$total\r\n" +
                "Accept-Ranges: bytes\r\n" +
                "Connection: close\r\n\r\n"
            output.write(head.toByteArray())
            if (method == "GET") copyRange(file, rangeStart, length, output)
        } else {
            val head = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: $mime\r\n" +
                "Content-Length: $total\r\n" +
                "Accept-Ranges: bytes\r\n" +
                "Connection: close\r\n\r\n"
            output.write(head.toByteArray())
            if (method == "GET") copyRange(file, 0, total, output)
        }
        output.flush()
    }

    private fun copyRange(file: File, start: Long, length: Long, out: OutputStream) {
        FileInputStream(file).use { fis ->
            var skipped = 0L
            while (skipped < start) {
                val n = fis.skip(start - skipped)
                if (n <= 0) break
                skipped += n
            }
            val buf = ByteArray(64 * 1024)
            var left = length
            while (left > 0) {
                val want = minOf(buf.size.toLong(), left).toInt()
                val n = fis.read(buf, 0, want)
                if (n < 0) break
                out.write(buf, 0, n)
                left -= n
            }
        }
    }

    private fun readLine(input: java.io.InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\r'.code) {
                val next = input.read()
                if (next == '\n'.code) return sb.toString()
                if (next >= 0) sb.append(next.toChar())
                return sb.toString()
            }
            if (b == '\n'.code) return sb.toString()
            sb.append(b.toChar())
        }
    }

    companion object {
        fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "flv" -> "video/x-flv"
            "3gp" -> "video/3gpp"
            "ts" -> "video/mp2t"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            "m4a" -> "audio/x-m4a"
            "aac" -> "audio/aac"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            else -> "application/octet-stream"
        }
    }
}
