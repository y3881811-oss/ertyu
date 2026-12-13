package com.ertyu.model

import com.ertyu.engine.DexAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow

data class SmaliEditState(
    val visible: Boolean = false,
    val className: String = "",
    val original: String = "",
    val current: String = "",
    val busy: Boolean = false,
    val message: String = ""
)

object SmaliEditHolder { val state = MutableStateFlow(SmaliEditState()) }

data class DexMapState(
    val visible: Boolean = false,
    val busy: Boolean = false,
    val message: String = "",
    val previewCount: Int = 0,
    val preview: List<Pair<String, String>> = emptyList()
)

object DexMapHolder { val state = MutableStateFlow(DexMapState()) }
