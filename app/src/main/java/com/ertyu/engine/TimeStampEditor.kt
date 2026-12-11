package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object TimeStampEditor {

    data class Times(val modified: Long, val accessed: Long)

    suspend fun read(file: File): Times = withContext(Dispatchers.IO) {
        Times(file.lastModified(), try { java.nio.file.Files.getLastModifiedTime(file.toPath()).toMillis() } catch (_: Exception) { file.lastModified() })
    }

    suspend fun apply(file: File, modified: Long, accessed: Long = modified): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (modified <= 0) throw IllegalArgumentException("时间无效")
                java.nio.file.Files.setLastModifiedTime(file.toPath(), java.nio.file.attribute.FileTime.fromMillis(modified))
                try {
                    java.nio.file.Files.setLastAccessTime(file.toPath(), java.nio.file.attribute.FileTime.fromMillis(accessed))
                } catch (_: Exception) {
                }
                Unit
            }
        }
}
