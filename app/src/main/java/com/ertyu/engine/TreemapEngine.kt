package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class TreemapNode(
    val name: String,
    val path: String,
    val size: Long,
    val isDirectory: Boolean
)

/** 计算某目录下直接子项的大小（目录递归累加），用于方块图 */
object TreemapEngine {

    private const val MAX_CHILDREN = 400
    private const val MAX_FILES = 200_000

    suspend fun children(dir: File): List<TreemapNode> = withContext(Dispatchers.IO) {
        val out = ArrayList<TreemapNode>()
        val list = try { dir.listFiles() } catch (e: Exception) { null } ?: return@withContext emptyList()
        var budget = MAX_FILES
        for (f in list.take(MAX_CHILDREN)) {
            if (VaultGuard.isVaultPath(f.absolutePath) || VaultGuard.isVaultDirName(f.name)) continue
            val size = if (f.isDirectory) {
                val r = dirSize(f, budget)
                budget -= r.second
                r.first
            } else {
                try { f.length() } catch (e: Exception) { 0L }
            }
            if (size > 0 || f.isDirectory) {
                out.add(TreemapNode(f.name, f.absolutePath, size, f.isDirectory))
            }
        }
        out.sortedByDescending { it.size }
    }

    private fun dirSize(dir: File, budget: Int): Pair<Long, Int> {
        if (budget <= 0) return 0L to 0
        var total = 0L
        var used = 0
        val stack = ArrayDeque<File>()
        stack.addLast(dir)
        while (stack.isNotEmpty() && used < budget) {
            val d = stack.removeLast()
            val kids = try { d.listFiles() } catch (e: Exception) { null } ?: continue
            for (k in kids) {
                used++
                if (k.isDirectory) {
                    if (VaultGuard.isVaultDirName(k.name)) continue
                    stack.addLast(k)
                } else {
                    total += try { k.length() } catch (e: Exception) { 0L }
                }
                if (used >= budget) break
            }
        }
        return total to used
    }
}
