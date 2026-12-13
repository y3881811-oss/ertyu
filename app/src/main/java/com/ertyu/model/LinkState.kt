package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class LinkState(
    val visible: Boolean = false,
    val sourcePath: String = "",
    val sourceName: String = "",
    val name: String = ""
)

object LinkHolder {
    val state = MutableStateFlow(LinkState())
}
