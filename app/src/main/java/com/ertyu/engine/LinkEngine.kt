package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 硬链接 / 软链接创建 */
object LinkEngine {

    sealed class Result {
        object Success : Result()
        data class Failure(val message: String) : Result()
    }

    suspend fun createHardLink(source: File, targetDir: File, name: String): Result = withContext(Dispatchers.IO) {
        try {
            if (!source.isFile) return@withContext Result.Failure("只能给文件创建硬链接")
            val target = uniqueTarget(targetDir, name)
            val ok = java.nio.file.Files.createLink(
                target.toPath(), source.toPath()
            ) != null
            if (ok) Result.Success else Result.Failure("创建失败")
        } catch (e: Exception) {
            // 跨设备或 FAT/exFAT 不支持硬链接
            Result.Failure("无法创建硬链接：${e.message}")
        }
    }

    suspend fun createSymlink(source: File, targetDir: File, name: String): Result = withContext(Dispatchers.IO) {
        try {
            val target = uniqueTarget(targetDir, name)
            java.nio.file.Files.createSymbolicLink(target.toPath(), java.nio.file.Paths.get(source.absolutePath))
            Result.Success
        } catch (e: Exception) {
            Result.Failure("无法创建软链接：${e.message}（可能需要 root 或 Shizuku）")
        }
    }

    private fun uniqueTarget(dir: File, name: String): File {
        var f = File(dir, name)
        var i = 1
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) "." + name.substringAfterLast('.') else ""
        while (f.exists()) {
            f = File(dir, "${base}_${i++}$ext")
        }
        return f
    }
}
