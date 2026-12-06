package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class FolderTemplateState(
    val visible: Boolean = false,
    val isLeft: Boolean = true,
    val name: String = "",
    val selectedTemplate: Int = -1
)

object FolderTemplateHolder {
    val state = MutableStateFlow(FolderTemplateState())
}
