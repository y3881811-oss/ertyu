package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class BackupState(
    val visible: Boolean = false,
    val busy: Boolean = false,
    val progressText: String = ""
)

object BackupHolder {
    val state = MutableStateFlow(BackupState())
}
