package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class FileProperties(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val childCount: Int,
    val lastModified: Long,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canExecute: Boolean,
    val mimeType: String?,
    val sha256: String? = null,
    val mode: String? = null
)

object FilePropertiesEngine {

    suspend fun collect(context: Context, file: File, withHash: Boolean): Result<FileProperties> =
        withContext(Dispatchers.IO) {
            runCatching {
                val count = if (file.isDirectory) (file.list()?.size ?: 0) else 0
                val size = if (file.isDirectory) ItemSizeEngine.calculate(file).bytes else file.length()
                val mime = try {
                    android.webkit.MimeTypeMap.getSingleton()
                        .getMimeTypeFromExtension(file.extension.lowercase())
                } catch (_: Exception) { null }
                val hash = if (withHash && file.isFile) FileChecksum.calculate(file, "SHA-256") else null
                FileProperties(
                    path = file.absolutePath,
                    name = file.name,
                    isDirectory = file.isDirectory,
                    size = size,
                    childCount = count,
                    lastModified = file.lastModified(),
                    canRead = file.canRead(),
                    canWrite = file.canWrite(),
                    canExecute = file.canExecute(),
                    mimeType = mime,
                    sha256 = hash,
                    mode = mode
                )
            }
        }
}
