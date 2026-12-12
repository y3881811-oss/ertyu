package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

data class DeepDiff(val path: String, val kind: String, val leftHash: String?, val rightHash: String?)

/** 内容级目录对比：同名同大小但内容不同的文件 */
object DeepDirCompare {

    suspend fun compare(
        left: File,
        right: File,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): List<DeepDiff> = withContext(Dispatchers.IO) {
        val leftFiles = ArrayList<File>()
        val rightFiles = ArrayList<File>()
        fun walk(dir: File, out: ArrayList<File>) {
            dir.listFiles()?.forEach { f ->
                if (f.isDirectory) walk(f, out) else if (!VaultGuard.isVaultPath(f.absolutePath)) out.add(f)
            }
        }
        walk(left, leftFiles)
        walk(right, rightFiles)

        val rightMap = HashMap<String, File>()
        rightFiles.forEach { rightMap[it.absolutePath.removePrefix(right.absolutePath).trimStart('/')] = it }

        val out = ArrayList<DeepDiff>()
        var done = 0
        for (lf in leftFiles) {
            currentCoroutineContext().ensureActive()
            val rel = lf.absolutePath.removePrefix(left.absolutePath).trimStart('/')
            val rf = rightMap[rel]
            if (rf == null) {
                out.add(DeepDiff(rel, "仅左侧", null, null))
            } else if (lf.length() != rf.length()) {
                out.add(DeepDiff(rel, "大小不同", null, null))
            } else {
                val lh = FileChecksum.calculate(lf, "SHA-256")
                val rh = FileChecksum.calculate(rf, "SHA-256")
                if (lh != null && rh != null && !lh.equals(rh, true)) {
                    out.add(DeepDiff(rel, "内容不同", lh, rh))
                }
            }
            done++
            onProgress(done, leftFiles.size)
        }
        rightMap.keys.filterNot { k -> leftFiles.any { it.absolutePath.removePrefix(left.absolutePath).trimStart('/') == k } }
            .forEach { out.add(DeepDiff(it, "仅右侧", null, null)) }
        out
    }
}
