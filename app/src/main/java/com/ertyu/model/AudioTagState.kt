package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class AudioTagState(
    val visible: Boolean = false,
    val path: String = "",
    val name: String = "",
    val loading: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val year: String = ""
)

object AudioTagHolder {
    val state = MutableStateFlow(AudioTagState())
}
