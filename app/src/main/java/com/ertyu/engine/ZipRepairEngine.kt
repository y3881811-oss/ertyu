package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 修复损坏的 ZIP：不依赖中央目录，用 ZipInputStream 顺序扫描能读出的条目，
 * 重新写入一个新包（先写临时文件，成功后替换原包）。
 */
object ZipRepairEngine {

    suspend fun repair(file: File): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.name.endsWith(".zip", true)) throw IllegalArgumentException("只支持 ZIP 修复")
            val tmp = File(file.parentFile, ".${file.name}.repair_tmp")
            if (tmp.exists()) tmp.delete()

            var recovered = 0
            var failed = 0
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { out ->
                ZipInputStream(BufferedInputStream(file.inputStream())).use { input ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val entry = try {
                            input.nextEntry
                        } catch (e: Exception) {
                            failed++
                            break
                        } ?: break
                        if (entry.name.isBlank()) continue
                        val target = ZipEntry(entry.name)
                        out.putNextEntry(target)
                        if (!entry.isDirectory) {
                            try {
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = try {
                                        input.read(buf)
                                    } catch (e: Exception) {
                                        -1
                                    }
                                    if (n <= 0) break
                                    out.write(buf, 0, n)
                                }
                                recovered++
                            } catch (e: Exception) {
                                failed++
                            }
                        }
                        try { out.closeEntry() } catch (_: Exception) { failed++ }
                        try { input.closeEntry() } catch (_: Exception) {}
                    }
                }
            }
            if (recovered == 0) {
                tmp.delete()
                throw IllegalStateException("没有可恢复的条目")
            }
            // 校验新包
            java.util.zip.ZipFile(tmp).use { check ->
                if (check.size() <= 0) {
                    tmp.delete()
                    throw IllegalStateException("修复结果校验失败")
                }
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            recovered to failed
        }
    }
}
