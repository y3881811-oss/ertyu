package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class PdfState(
    val visible: Boolean = false,
    val path: String = "",
    val name: String = "",
    val pageCount: Int = 0,
    val pageIndex: Int = 0,
    val loading: Boolean = false
)

object PdfHolder {
    val state = MutableStateFlow(PdfState())
}
