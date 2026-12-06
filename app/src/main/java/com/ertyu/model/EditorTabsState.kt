package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class EditorTab(
    val uriString: String,
    val fileName: String,
    val content: String,
    val originalContent: String
)

object EditorTabsHolder {
    val tabs = MutableStateFlow<List<EditorTab>>(emptyList())
    val activeIndex = MutableStateFlow(0)
}
