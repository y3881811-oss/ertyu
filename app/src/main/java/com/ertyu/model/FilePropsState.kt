package com.ertyu.model

import com.ertyu.engine.FileProperties
import kotlinx.coroutines.flow.MutableStateFlow

data class FilePropsState(
    val visible: Boolean = false,
    val props: FileProperties? = null,
    val loading: Boolean = false,
    val withHash: Boolean = false
)

object FilePropsHolder {
    val state = MutableStateFlow(FilePropsState())
}
