package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class LargeTextState(
    val visible: Boolean = false,
    val fileName: String = "",
    val path: String = "",
    val totalBytes: Long = 0L,
    val text: String = "",
    val truncated: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val item: FileItem? = null
)

object LargeTextHolder {
    val state = MutableStateFlow(LargeTextState())
}
