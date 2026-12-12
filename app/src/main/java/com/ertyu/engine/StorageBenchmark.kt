package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

data class SpeedResult(val writeMBps: Double, val readMBps: Double, val fileSizeMb: Int)

/** 顺序读写测速：写临时文件再读回，结束删除 */
object StorageBenchmark {

    suspend fun run(dir: File, sizeMb: Int = 32): Result<SpeedResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!dir.isDirectory) throw IllegalArgumentException("目录不存在")
            val f = File(dir, ".eyu_speedtest_${System.currentTimeMillis()}.tmp")
            val chunk = ByteArray(1024 * 1024)
            kotlin.random.Random.nextBytes(chunk)
            val writeStart = System.currentTimeMillis()
            f.outputStream().buffered().use { out ->
                repeat(sizeMb) { n ->
                    currentCoroutineContext().ensureActive()
                    out.write(chunk)
                }
            }
            val writeMs = (System.currentTimeMillis() - writeStart).coerceAtLeast(1)

            val readStart = System.currentTimeMillis()
            var readBytes = 0L
            f.inputStream().buffered().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    readBytes += n
                }
            }
            val readMs = (System.currentTimeMillis() - readStart).coerceAtLeast(1)
            f.delete()

            val mb = sizeMb.toDouble()
            SpeedResult(
                writeMBps = mb * 1000 / writeMs,
                readMBps = readBytes / 1024.0 / 1024.0 * 1000 / readMs,
                fileSizeMb = sizeMb
            )
        }
    }
}
