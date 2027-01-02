package com.ertyu.model

import com.ertyu.engine.MediaLibrary
import kotlinx.coroutines.flow.MutableStateFlow

data class MediaLibraryState(
    val visible: Boolean = false,
    val kind: MediaLibrary.Kind = MediaLibrary.Kind.IMAGES,
    val items: List<MediaLibrary.MediaItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

object MediaLibraryHolder {
    val state = MutableStateFlow(MediaLibraryState())
}
