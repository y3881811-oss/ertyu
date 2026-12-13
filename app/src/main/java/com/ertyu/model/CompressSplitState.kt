package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class CompressSplitState(
    val visible: Boolean = false,
    val paths: List<String> = emptyList(),
    val busy: Boolean = false,
    val progressText: String = ""
)

object CompressSplitHolder {
    val state = MutableStateFlow(CompressSplitState())
}
