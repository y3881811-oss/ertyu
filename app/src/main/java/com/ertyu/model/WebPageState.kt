package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 内置 WebView 网页浏览页状态 */
data class WebPageState(
    val visible: Boolean = false,
    val title: String = "",
    val sourcePath: String = "",
    val htmlPath: String = "",
    val isTemp: Boolean = false,
    val canEdit: Boolean = false,
    val loading: Boolean = false,
    val reloadKey: Int = 0
)

object WebPageHolder {
    val state = MutableStateFlow(WebPageState())
}
