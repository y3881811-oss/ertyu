package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class ArchiveTextEditState(
    val visible: Boolean = false,
    val archivePath: String = "",
    val entryPath: String = "",
    val text: String = "",
    val error: String? = null,
    val busy: Boolean = false,
    val encrypted: Boolean = false,
    val password: String? = null
)

object ArchiveTextEditHolder {
    val state = MutableStateFlow(ArchiveTextEditState())
}
