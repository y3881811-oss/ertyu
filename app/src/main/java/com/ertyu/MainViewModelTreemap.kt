package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.TreemapEngine
import com.ertyu.engine.TreemapNode
import com.ertyu.model.TreemapHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openTreemap(dir: File) {
    TreemapHolder.state.value = com.ertyu.model.TreemapState(
        visible = true,
        rootPath = dir.absolutePath,
        title = dir.name.ifBlank { dir.absolutePath },
        breadcrumbs = listOf(dir.absolutePath),
        busy = true
    )
    loadTreemap(dir)
}

private fun MainViewModel.loadTreemap(dir: File) {
    viewModelScope.launch {
        TreemapHolder.state.update { it.copy(busy = true) }
        val nodes = TreemapEngine.children(dir)
        val total = nodes.sumOf { it.size }
        TreemapHolder.state.update {
            it.copy(nodes = nodes, totalSize = total, busy = false, title = dir.name.ifBlank { dir.absolutePath })
        }
    }
}

private fun MainViewModel.closeTreemap() {
    TreemapHolder.state.value = com.ertyu.model.TreemapState()
}

fun MainViewModel.enterTreemap(node: TreemapNode) {
    if (!node.isDirectory) {
        showToast("${node.name}（${com.ertyu.engine.ItemSizeEngine.format(node.size)}）")
        return
    }
    TreemapHolder.state.update { it.copy(breadcrumbs = it.breadcrumbs + node.path) }
    loadTreemap(File(node.path))
}

fun MainViewModel.exitTreemap() {
    val crumbs = TreemapHolder.state.value.breadcrumbs
    if (crumbs.size <= 1) {
        closeTreemap()
        return
    }
    val parent = crumbs.dropLast(1)
    TreemapHolder.state.update { it.copy(breadcrumbs = parent) }
    loadTreemap(File(parent.last()))
}

fun MainViewModel.dismissTreemap() = closeTreemap()
