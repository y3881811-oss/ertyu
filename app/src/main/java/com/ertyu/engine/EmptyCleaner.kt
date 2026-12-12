package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

data class EmptyTarget(val path: String, val name: String, val isDirectory: Boolean, val size: Long)

object EmptyCleaner {
    suspend fun scan(root: File, maxDirs: Int = 100_000): List<EmptyTarget> = withContext(Dispatchers.IO) {
        val out = ArrayList<EmptyTarget>()
        var used = 0
        suspend fun walk(dir: File) {
            currentCoroutineContext().ensureActive()
            used++
            if (used > maxDirs) return
            val kids = try { dir.listFiles() } catch (e: Exception) { null } ?: return
            var hasContent = false
            for (f in kids) {
                if (VaultGuard.isVaultDirName(f.name)) continue
                if (f.isDirectory) {
                    walk(f)
                    if (f.listFiles()?.isNotEmpty() == true) hasContent = true
                } else {
                    if (f.length() == 0L) {
                        out.add(EmptyTarget(f.absolutePath, f.name, false, 0L))
                    } else {
                        hasContent = true
                    }
                }
            }
            // 空目录（不删根目录）
            if (!hasContent && kids.isNotEmpty() && dir.absolutePath != root.absolutePath) {
                out.add(EmptyTarget(dir.absolutePath, dir.name, true, 0L))
            }
        }
        walk(root)
        out
    }
}
