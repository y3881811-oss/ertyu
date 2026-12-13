package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class TtsState(
    val visible: Boolean = false,
    val content: String = "",
    val speaking: Boolean = false,
    val ready: Boolean = false,
    val position: Int = 0
)

object TtsHolder {
    val state = MutableStateFlow(TtsState())
}
