package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class BatchNewFileState(
    val visible: Boolean = false,
    val isLeft: Boolean = true,
    val creating: Boolean = false
)

object BatchNewFileHolder {
    val state = MutableStateFlow(BatchNewFileState())
}
