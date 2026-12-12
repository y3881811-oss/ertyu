package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

data class ExtStat(val ext: String, val count: Int, val size: Long)

object ExtensionStats {
    suspend fun collect(dir: File, maxFiles: Int = 200_000): List<ExtStat> = withContext(Dispatchers.IO) {
        val map = HashMap<String, Pair<Int, Long>>()
        var used = 0
        suspend fun walk(d: File) {
            val kids = try { d.listFiles() } catch (e: Exception) { null } ?: return
            for (f in kids) {
                currentCoroutineContext().ensureActive()
                used++
                if (used > maxFiles) return
                if (f.isDirectory) {
                    if (!VaultGuard.isVaultDirName(f.name)) walk(f)
                } else {
                    val ext = f.name.substringAfterLast('.', "").lowercase().ifBlank { "(无扩展名)" }
                    val cur = map[ext] ?: (0 to 0L)
                    map[ext] = (cur.first + 1) to (cur.second + f.length())
                }
            }
        }
        walk(dir)
        map.map { ExtStat(it.key, it.value.first, it.value.second) }
            .sortedByDescending { it.size }
    }
}
