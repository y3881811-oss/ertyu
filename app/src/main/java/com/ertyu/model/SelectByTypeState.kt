package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class TypeCount(val ext: String, val count: Int)

data class SelectByTypeState(
    val visible: Boolean = false,
    val isLeft: Boolean = true,
    val types: List<TypeCount> = emptyList()
)

object SelectByTypeHolder {
    val state = MutableStateFlow(SelectByTypeState())
}
