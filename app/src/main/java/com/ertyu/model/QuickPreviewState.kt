package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class QuickPreviewState(
    val visible: Boolean = false,
    val title: String = "",
    val lines: List<String> = emptyList(),
    val imagePath: String? = null
)

object QuickPreviewHolder {
    val state = MutableStateFlow(QuickPreviewState())
}
