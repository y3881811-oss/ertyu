package com.ertyu.engine

import android.os.Build
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.ertyu.model.VolumeUsage

object StorageOverviewEngine {

    suspend fun volumes(): List<VolumeUsage> = withContext(Dispatchers.IO) {
        StorageScanner.scanAll().mapNotNull { v ->
            try {
                val stat = StatFs(v.path)
                val total: Long
                val free: Long
                total = stat.totalBytes
                free = stat.availableBytes
                if (total <= 0) return@mapNotNull null
                VolumeUsage(v.name, v.path, total, (total - free).coerceAtLeast(0), free)
            } catch (_: Exception) {
                null
            }
        }
    }

    /** 内部存储按扩展名统计占用（最多 50 万文件） */
    suspend fun byType(root: File): List<Pair<String, Long>> = withContext(Dispatchers.IO) {
        val map = HashMap<String, Long>()
        var count = 0
        root.walkTopDown().forEach { f ->
            if (!f.isFile || VaultGuard.isVaultPath(f.absolutePath)) return@forEach
            if (count++ > 500_000) return@forEach
            val ext = f.extension.lowercase().ifBlank { "无扩展名" }
            val len = try { f.length() } catch (_: Exception) { 0L }
            map[ext] = (map[ext] ?: 0L) + len
        }
        map.toList().sortedByDescending { it.second }.take(12)
    }
}
