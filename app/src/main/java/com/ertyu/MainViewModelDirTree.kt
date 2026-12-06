package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.DirTreeEngine
import com.ertyu.engine.TreeNode
import com.ertyu.model.DirTreeHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openDirTree(root: File) {
    DirTreeHolder.state.value = com.ertyu.model.DirTreeState(visible = true, rootPath = root.absolutePath)
    reloadDirTree()
}

private fun MainViewModel.reloadDirTree() {
    val st = DirTreeHolder.state.value
    if (st.rootPath.isBlank()) return
    viewModelScope.launch {
        DirTreeHolder.state.update { it.copy(loading = true) }
        val roots = DirTreeEngine.children(File(st.rootPath), 0)
        // 展开已展开目录的子节点
        val out = ArrayList<TreeNode>(roots)
        suspend fun addChildren(nodes: List<TreeNode>) {
            nodes.forEach { n ->
                if (n.file.isDirectory && DirTreeHolder.state.value.expanded.contains(n.file.absolutePath)) {
                    val kids = DirTreeEngine.children(n.file, n.depth + 1)
                    out.add(n.copy(isExpanded = true, isLoaded = true))
                    out.addAll(kids)
                    addChildren(kids)
                }
            }
        }
        addChildren(roots)
        DirTreeHolder.state.update { it.copy(nodes = out, loading = false) }
    }
}

fun MainViewModel.toggleDirTreeNode(node: TreeNode) {
    val st = DirTreeHolder.state.value
    if (!node.file.isDirectory) {
        showToast(node.file.absolutePath)
        return
    }
    val path = node.file.absolutePath
    val expanded = if (st.expanded.contains(path)) st.expanded - path else st.expanded + path
    DirTreeHolder.state.update { it.copy(expanded = expanded) }
    reloadDirTree()
}

fun MainViewModel.closeDirTree() {
    DirTreeHolder.state.value = com.ertyu.model.DirTreeState()
}
