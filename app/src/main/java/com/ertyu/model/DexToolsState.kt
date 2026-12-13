package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class DexSearchState(
    val visible: Boolean = false,
    val query: String = "",
    val matches: List<Int> = emptyList(),
    val current: Int = 0
)

object DexSearchHolder { val state = MutableStateFlow(DexSearchState()) }
