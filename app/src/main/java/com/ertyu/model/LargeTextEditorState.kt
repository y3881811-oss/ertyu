package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 大文本编辑器（sora-editor）状态：只存标量，不存整段文本 */
data class LargeTextEditorState(
    val visible: Boolean = false,
    val fileName: String = "",
    val path: String = "",
    val sizeBytes: Long = 0L,
    val loading: Boolean = false,
    val error: String? = null,
    val dirty: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1,
    val lineCount: Int = 0,
    val charCount: Long = 0L,
    val fontSize: Float = 14f,
    val saving: Boolean = false,
    val contentVersion: Int = 0,
    val charsetName: String = "UTF-8",
    val item: FileItem? = null
)

object LargeTextEditorHolder {
    val state = MutableStateFlow(LargeTextEditorState())
}
