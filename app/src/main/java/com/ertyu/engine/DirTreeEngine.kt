package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class TreeNode(
    val file: File,
    val depth: Int,
    val isExpanded: Boolean = false,
    val isLoaded: Boolean = false
)

/** 目录树：按需展开子节点 */
object DirTreeEngine {

    suspend fun children(dir: File, depth: Int): List<TreeNode> = withContext(Dispatchers.IO) {
        val list = try { dir.listFiles() } catch (e: Exception) { null } ?: return@withContext emptyList()
        list.filter { !VaultGuard.isVaultPath(it.absolutePath) }
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            .map { TreeNode(it, depth) }
    }
}
