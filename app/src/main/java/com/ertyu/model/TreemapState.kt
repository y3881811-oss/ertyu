package com.ertyu.model

import com.ertyu.engine.TreemapNode
import kotlinx.coroutines.flow.MutableStateFlow

data class TreemapState(
    val visible: Boolean = false,
    val rootPath: String = "",
    val title: String = "",
    val breadcrumbs: List<String> = emptyList(),
    val nodes: List<TreemapNode> = emptyList(),
    val totalSize: Long = 0L,
    val busy: Boolean = false
)

object TreemapHolder {
    val state = MutableStateFlow(TreemapState())
}
