package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class ImageBatchState(
    val visible: Boolean = false,
    val paths: List<String> = emptyList(),
    val busy: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val current: String = ""
)

object ImageBatchHolder {
    val state = MutableStateFlow(ImageBatchState())
}
