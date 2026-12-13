package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class ImageStitchState(
    val visible: Boolean = false,
    val paths: List<String> = emptyList(),
    val busy: Boolean = false
)

object ImageStitchHolder {
    val state = MutableStateFlow(ImageStitchState())
}
