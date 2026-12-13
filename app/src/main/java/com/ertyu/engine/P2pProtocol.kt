package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * 点对点文件传输的简易协议（独立新文件），蓝牙 RFCOMM 与 WiFi Direct TCP 共用。
 * 格式：[int 名称字节数][名称 UTF-8][long 文件长度][文件内容]，逐文件连续发送。
 */
object P2pProtocol {
    private const val BUF = 64 * 1024

    suspend fun sendFiles(
        out: OutputStream,
        files: List<Pair<File, String>>,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val dos = DataOutputStream(out)
        val totalAll = files.sumOf { it.first.length().coerceAtLeast(0) }
        var doneAll = 0L
        for ((file, name) in files) {
            if (!file.isFile) continue
            val bytes = name.toByteArray(Charsets.UTF_8)
            dos.writeInt(bytes.size)
            dos.write(bytes)
            dos.writeLong(file.length())
            val input = file.inputStream().buffered()
            var done = 0L
            val buf = ByteArray(BUF)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                dos.write(buf, 0, n)
                done += n
                onProgress(doneAll + done, totalAll, name)
            }
            input.close()
            doneAll += file.length()
            dos.flush()
        }
        dos.flush()
    }

    suspend fun receiveOne(input: InputStream, saveDir: File): String? = withContext(Dispatchers.IO) {
        val dis = DataInputStream(input)
        val nameLen = dis.readInt()
        if (nameLen <= 0 || nameLen > 1024) return@withContext null
        val nameBytes = ByteArray(nameLen)
        dis.readFully(nameBytes)
        val rawName = String(nameBytes, Charsets.UTF_8)
        val size = dis.readLong()
        if (size < 0) return@withContext null
        saveDir.mkdirs()
        val safe = rawName.replace("/", "_").replace("\\", "_")
        val target = File(saveDir, safe)
        val out = FileOutputStream(target).buffered()
        val buf = ByteArray(BUF)
        var left = size
        while (left > 0) {
            val n = dis.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n <= 0) break
            out.write(buf, 0, n)
            left -= n
        }
        out.flush()
        out.close()
        target.absolutePath
    }

    suspend fun receiveOneWithProgress(
        input: InputStream,
        saveDir: File,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): String? = withContext(Dispatchers.IO) {
        val dis = DataInputStream(input)
        val nameLen = dis.readInt()
        if (nameLen <= 0 || nameLen > 1024) return@withContext null
        val nameBytes = ByteArray(nameLen)
        dis.readFully(nameBytes)
        val rawName = String(nameBytes, Charsets.UTF_8)
        val size = dis.readLong()
        if (size < 0) return@withContext null
        saveDir.mkdirs()
        val safe = rawName.replace("/", "_").replace("\\", "_")
        val target = File(saveDir, safe)
        val out = FileOutputStream(target).buffered()
        val buf = ByteArray(BUF)
        var done = 0L
        while (done < size) {
            val n = dis.read(buf, 0, minOf(buf.size.toLong(), size - done).toInt())
            if (n <= 0) break
            out.write(buf, 0, n)
            done += n
            onProgress(done, size, rawName)
        }
        out.flush()
        out.close()
        target.absolutePath
    }
}
