package com.ertyu.model

import com.ertyu.engine.DlnaCaster
import kotlinx.coroutines.flow.MutableStateFlow

data class DlnaCastState(
    val visible: Boolean = false,
    val discovering: Boolean = false,
    val devices: List<DlnaCaster.Renderer> = emptyList(),
    val castingTo: String = "",
    val message: String = ""
)

object DlnaCastHolder {
    val state = MutableStateFlow(DlnaCastState())
}
