package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

data class LinkInfo(
    val inode: String,
    val links: Long,
    val isSymbolic: Boolean,
    val target: String?,
    val size: Long
)

object LinkInfoEngine {
    suspend fun of(file: File): Result<LinkInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) throw IllegalStateException("文件不存在")
            val path = file.toPath()
            val attrs = Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java)
            val inode = try {
                Files.getAttribute(path, "unix:ino").toString()
            } catch (_: Exception) { "-" }
            val links = try {
                (Files.getAttribute(path, "unix:nlink") as? Number)?.toLong() ?: 0L
            } catch (_: Exception) { 0L }
            val sym = Files.isSymbolicLink(path)
            val target = if (sym) Files.readSymbolicLink(path).toString() else null
            LinkInfo(inode, links, sym, target, attrs.size())
        }
    }
}
