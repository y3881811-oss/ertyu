package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class DownloadState(
    val visible: Boolean = false,
    val url: String = "",
    val fileName: String = "",
    val downloading: Boolean = false,
    val done: Long = 0L,
    val total: Long = 0L,
    val message: String = ""
) {
    val percent: Int get() = if (total > 0) ((done * 100) / total).toInt() else 0
}

object DownloadHolder {
    val state = MutableStateFlow(DownloadState())
}
