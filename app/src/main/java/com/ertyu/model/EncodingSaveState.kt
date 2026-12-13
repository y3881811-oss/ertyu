package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class EncodingSaveState(
    val visible: Boolean = false,
    val content: String = "",
    val sourceName: String = ""
)

object EncodingSaveHolder {
    val state = MutableStateFlow(EncodingSaveState())
}
