package com.ertyu.model

import com.ertyu.engine.ExifInfo
import kotlinx.coroutines.flow.MutableStateFlow

data class ExifState(
    val visible: Boolean = false,
    val path: String = "",
    val name: String = "",
    val info: ExifInfo? = null,
    val busy: Boolean = false
)

object ExifHolder {
    val state = MutableStateFlow(ExifState())
}
