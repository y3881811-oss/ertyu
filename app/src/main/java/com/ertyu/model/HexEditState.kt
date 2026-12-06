package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class HexEditState(
    val visible: Boolean = false,
    val path: String = "",
    val name: String = "",
    val lines: List<String> = emptyList(),
    val loading: Boolean = false,
    val dirty: Boolean = false
)

object HexEditHolder {
    val state = MutableStateFlow(HexEditState())
}
