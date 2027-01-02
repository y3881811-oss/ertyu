package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class OfficePreviewState(
    val visible: Boolean = false,
    val fileName: String = "",
    val kind: String = "",
    val text: String = "",
    val loading: Boolean = false,
    val error: String? = null
)

object OfficePreviewHolder {
    val state = MutableStateFlow(OfficePreviewState())
}
