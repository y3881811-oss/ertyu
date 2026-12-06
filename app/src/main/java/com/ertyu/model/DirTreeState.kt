package com.ertyu.model

import com.ertyu.engine.TreeNode
import kotlinx.coroutines.flow.MutableStateFlow

data class DirTreeState(
    val visible: Boolean = false,
    val rootPath: String = "",
    val nodes: List<TreeNode> = emptyList(),
    val expanded: Set<String> = emptySet(),
    val loading: Boolean = false
)

object DirTreeHolder {
    val state = MutableStateFlow(DirTreeState())
}
