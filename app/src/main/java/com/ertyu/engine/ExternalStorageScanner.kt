package com.ertyu.engine

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import java.io.File

/**
 * 外接存储（USB OTG U 盘 / SD 卡）扫描（独立新文件）。
 * Android 11+ 用 StorageManager 列出可移动卷；老系统或拿不到路径时回退扫描 /storage 下的卷目录。
 */
object ExternalStorageScanner {

    data class ExtVolume(
        val id: String,
        val name: String,
        val path: String,
        val removable: Boolean,
        val totalBytes: Long,
        val freeBytes: Long
    )

    fun list(context: Context): List<ExtVolume> {
        val out = LinkedHashMap<String, ExtVolume>()
        val internalPath = Environment.getExternalStorageDirectory().absolutePath

        if (Build.VERSION.SDK_INT >= 30) {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEach { v ->
                val dir = try {
                    v.directory?.absolutePath
                } catch (_: Exception) {
                    null
                }
                if (dir != null && dir != internalPath) {
                    val stat = runCatching { StatFs(dir) }.getOrNull()
                    out[dir] = ExtVolume(
                        id = v.uuid ?: v.getDescription(context),
                        name = v.getDescription(context),
                        path = dir,
                        removable = v.isRemovable,
                        totalBytes = stat?.totalBytes ?: 0L,
                        freeBytes = stat?.availableBytes ?: 0L
                    )
                }
            }
        }

        // 回退：/storage 下形如 XXXX-XXXX 的卷目录
        val storageRoot = File("/storage")
        storageRoot.listFiles()?.forEach { f ->
            if (!f.isDirectory || f.absolutePath == internalPath) return@forEach
            if (f.name == "emulated" || f.name == "self") return@forEach
            if (out.containsKey(f.absolutePath)) return@forEach
            val looksExt = f.name.matches(Regex("[A-Za-z0-9]+-[A-Za-z0-9]+"))
            val sdkTooOld = Build.VERSION.SDK_INT < 30
            if ((looksExt || sdkTooOld) && f.canRead()) {
                val stat = runCatching { StatFs(f.absolutePath) }.getOrNull()
                out[f.absolutePath] = ExtVolume(
                    id = f.name,
                    name = "外接存储 (${f.name})",
                    path = f.absolutePath,
                    removable = true,
                    totalBytes = stat?.totalBytes ?: 0L,
                    freeBytes = stat?.availableBytes ?: 0L
                )
            }
        }

        return out.values.toList()
    }
}
