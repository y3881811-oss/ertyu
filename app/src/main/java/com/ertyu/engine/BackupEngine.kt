package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BackupConfig(
    val id: String,
    val name: String,
    val srcPath: String,
    val dstPath: String,
    val intervalDays: Int = 1,
    val deleteExtras: Boolean = false,
    val lastRunMs: Long = 0L
) {
    val src: File get() = File(srcPath)
    val dst: File get() = File(dstPath)
}

data class BackupResult(val copied: Int, val skipped: Int, val deleted: Int, val failed: Int)

/** 目录镜像式备份：只复制新增/改动文件，可选删除目标里多出来的文件 */
object BackupEngine {

    suspend fun run(
        config: BackupConfig,
        onProgress: (done: Int, total: Int, current: String) -> Unit = { _, _, _ -> }
    ): Result<BackupResult> = withContext(Dispatchers.IO) {
        runCatching {
            val srcRoot = config.src
            if (!srcRoot.isDirectory) throw IllegalStateException("源目录不存在：" + config.srcPath)
            val dstRoot = config.dst
            if (dstRoot.absolutePath.startsWith(srcRoot.absolutePath)) {
                throw IllegalStateException("目标目录不能放在源目录里")
            }
            dstRoot.mkdirs()

            val files = ArrayList<File>()
            srcRoot.walkTopDown().forEach { f ->
                if (f.isFile && !VaultGuard.isVaultPath(f.absolutePath)) files.add(f)
            }
            var copied = 0
            var skipped = 0
            var failed = 0
            files.forEachIndexed { index, f ->
                onProgress(index, files.size, f.name)
                val rel = f.absolutePath.removePrefix(srcRoot.absolutePath).trimStart('/')
                val target = File(dstRoot, rel)
                try {
                    val needCopy = !target.isFile ||
                        target.length() != f.length() ||
                        target.lastModified() != f.lastModified()
                    if (needCopy) {
                        target.parentFile?.mkdirs()
                        f.copyTo(target, overwrite = true)
                        target.setLastModified(f.lastModified())
                        copied++
                    } else {
                        skipped++
                    }
                } catch (e: Exception) {
                    AppLogger.e("Backup", "复制失败 ${f.name}", e)
                    failed++
                }
            }

            var deleted = 0
            if (config.deleteExtras) {
                val srcPaths = files.map { it.absolutePath.removePrefix(srcRoot.absolutePath) }.toSet()
                dstRoot.walkTopDown().forEach { f ->
                    if (f.isFile) {
                        val rel = f.absolutePath.removePrefix(dstRoot.absolutePath)
                        if (rel !in srcPaths) {
                            if (f.delete()) deleted++
                        }
                    }
                }
            }
            onProgress(files.size, files.size, "")
            BackupResult(copied, skipped, deleted, failed)
        }
    }
}
