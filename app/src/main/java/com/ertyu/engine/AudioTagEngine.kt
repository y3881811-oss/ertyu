package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

data class AudioTags(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val year: String = ""
)

/**
 * 极简 ID3v2 读写：只处理 TIT2 / TPE1 / TALB / TYER(TDRC)。
 * 写入时先写临时文件再替换，避免破坏原文件。
 */
object AudioTagEngine {

    fun isSupported(file: File): Boolean =
        file.extension.lowercase() in setOf("mp3", "flac", "m4a", "ogg", "wav")

    suspend fun read(file: File): AudioTags = withContext(Dispatchers.IO) {
        try {
            RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(10)
                if (raf.read(head) != 10 || head[0] != 'I'.code.toByte() ||
                    head[1] != 'D'.code.toByte() || head[2] != '3'.code.toByte()
                ) {
                    return@withContext AudioTags()
                }
                val version = head[3].toInt()
                val size = syncSafe(head, 6)
                val body = ByteArray(size)
                raf.read(body)
                parseFrames(body, version)
            }
        } catch (_: Exception) {
            AudioTags()
        }
    }

    suspend fun write(file: File, tags: AudioTags): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(file.parentFile, ".${file.name}.id3tmp")
            val oldTagSize: Long = RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(10)
                if (raf.read(head) == 10 && head[0] == 'I'.code.toByte() &&
                    head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()
                ) 10L + syncSafe(head, 6) else 0L
            }
            val tag = buildTag(tags)
            tmp.outputStream().use { out ->
                out.write(tag)
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(oldTagSize)
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = raf.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
            }
            if (tmp.length() < 128) throw IllegalStateException("写出的文件异常")
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            Unit
        }
    }

    private fun syncSafe(b: ByteArray, offset: Int): Int =
        ((b[offset].toInt() and 0x7F) shl 21) or
            ((b[offset + 1].toInt() and 0x7F) shl 14) or
            ((b[offset + 2].toInt() and 0x7F) shl 7) or
            (b[offset + 3].toInt() and 0x7F)

    private fun parseFrames(body: ByteArray, version: Int): AudioTags {
        var title = ""
        var artist = ""
        var album = ""
        var year = ""
        var pos = 0
        while (pos + 10 <= body.size) {
            val id = String(body, pos, 4, Charsets.ISO_8859_1)
            if (id == "\u0000\u0000\u0000\u0000" || id.isBlank()) break
            val rawSize = if (version >= 4) syncSafe(body, pos + 4) else beInt(body, pos + 4)
            if (rawSize <= 0 || pos + 10 + rawSize > body.size) break
            val data = body.copyOfRange(pos + 10, pos + 10 + rawSize)
            val text = decodeText(data)
            when (id) {
                "TIT2" -> title = text
                "TPE1" -> artist = text
                "TALB" -> album = text
                "TYER", "TDRC" -> year = text
            }
            pos += 10 + rawSize
        }
        return AudioTags(title, artist, album, year)
    }

    private fun beInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)

    private fun decodeText(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val enc = data[0].toInt()
        val bytes = data.copyOfRange(1, data.size)
        val charset = when (enc) {
            0 -> Charsets.ISO_8859_1
            1, 2 -> Charsets.UTF_16
            3 -> Charsets.UTF_8
            else -> Charsets.UTF_8
        }
        return try {
            String(bytes, charset).trim('\u0000', ' ', '\uFEFF')
        } catch (_: Exception) {
            ""
        }
    }

    private fun frame(id: String, text: String): ByteArray {
        if (text.isBlank()) return ByteArray(0)
        val payload = byteArrayOf(1) + text.toByteArray(Charsets.UTF_16) // 1 = UTF-16 with BOM
        val header = ByteArray(10)
        id.toByteArray(Charsets.ISO_8859_1).copyInto(header, 0)
        header[4] = ((payload.size shr 24) and 0xFF).toByte()
        header[5] = ((payload.size shr 16) and 0xFF).toByte()
        header[6] = ((payload.size shr 8) and 0xFF).toByte()
        header[7] = (payload.size and 0xFF).toByte()
        return header + payload
    }

    private fun buildTag(tags: AudioTags): ByteArray {
        val frames = listOf(
            frame("TIT2", tags.title),
            frame("TPE1", tags.artist),
            frame("TALB", tags.album),
            frame("TYER", tags.year)
        ).filter { it.isNotEmpty() }
        val bodySize = frames.sumOf { it.size }
        val header = ByteArray(10)
        header[0] = 'I'.code.toByte(); header[1] = 'D'.code.toByte(); header[2] = '3'.code.toByte()
        header[3] = 3; header[4] = 0 // v2.3
        header[5] = 0
        header[6] = ((bodySize shr 21) and 0x7F).toByte()
        header[7] = ((bodySize shr 14) and 0x7F).toByte()
        header[8] = ((bodySize shr 7) and 0x7F).toByte()
        header[9] = (bodySize and 0x7F).toByte()
        return header + frames.fold(ByteArray(0)) { acc, b -> acc + b }
    }
}
