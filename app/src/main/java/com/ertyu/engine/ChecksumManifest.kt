package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ManifestEntry(val path: String, val hash: String, val size: Long, val mtime: Long)

/** 校验清单：保存「路径+哈希」，之后可回读检查文件是否被改动 */
object ChecksumManifest {

    suspend fun build(files: List<File>, baseDir: File): List<ManifestEntry> =
        withContext(Dispatchers.IO) {
            files.filter { it.isFile }.mapNotNull { f ->
                val h = FileChecksum.calculate(f, "SHA-256")
                if (h == null) null else ManifestEntry(
                    path = f.absolutePath.removePrefix(baseDir.absolutePath).trimStart('/'),
                    hash = h, size = f.length(), mtime = f.lastModified()
                )
            }
        }

    suspend fun verify(baseDir: File, entries: List<ManifestEntry>): List<Pair<ManifestEntry, String>> =
        withContext(Dispatchers.IO) {
            entries.mapNotNull { e ->
                val f = File(baseDir, e.path)
                when {
                    !f.isFile -> e to "缺失"
                    else -> {
                        val h = FileChecksum.calculate(f, "SHA-256")
                        if (h == null) e to "无法读取"
                        else if (!h.equals(e.hash, true)) e to "已改动"
                        else null
                    }
                }
            }
        }

    fun toText(entries: List<ManifestEntry>): String = buildString {
        appendLine("# EYU 校验清单")
        entries.forEach { appendLine("${it.hash}  ${it.path}") }
    }

    fun parse(text: String): List<ManifestEntry> = text.lines().mapNotNull { line ->
        if (line.isBlank() || line.startsWith("#")) return@mapNotNull null
        val parts = line.split(Regex("\\s+"), limit = 2)
        if (parts.size == 2 && parts[0].length in 32..128) {
            ManifestEntry(parts[1], parts[0], 0L, 0L)
        } else null
    }
}
