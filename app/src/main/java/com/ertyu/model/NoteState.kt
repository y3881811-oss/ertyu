package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class NoteState(
    val visible: Boolean = false,
    val path: String = "",
    val name: String = "",
    val text: String = ""
)

object NoteHolder {
    val state = MutableStateFlow(NoteState())
}
