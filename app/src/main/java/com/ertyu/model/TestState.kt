package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class TestState(
    val visible: Boolean = false,
    val name: String = "",
    val testing: Boolean = false,
    val ok: Boolean = false,
    val entries: Int = 0,
    val message: String = ""
)

object TestStateHolder {
    val state = MutableStateFlow(TestState())
}
