package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class DeobfState(
    val visible: Boolean = false,
    val busy: Boolean = false,
    val message: String = "",
    val mappingLines: Int = 0,
    val mappings: List<com.ertyu.engine.MappingEntry> = emptyList(),
    val suggestions: List<Pair<String, String>> = emptyList(),
    val junkClasses: List<String> = emptyList()
)

object DeobfHolder { val state = MutableStateFlow(DeobfState()) }
