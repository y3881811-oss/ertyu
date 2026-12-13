package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class UndoRedoState(
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

object UndoRedoHolder {
    val state = MutableStateFlow(UndoRedoState())
}
