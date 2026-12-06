package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class MoveToState(
    val visible: Boolean = false,
    val isLeft: Boolean = true,
    val paths: List<String> = emptyList(),
    val targetPath: String = "",
    val busy: Boolean = false
)

object MoveToHolder {
    val state = MutableStateFlow(MoveToState())
}
