package com.ertyu.model

import java.io.File

data class SimilarImageGroup(val hash: String, val files: List<File>)

data class SimilarImageState(
    val isScanning: Boolean = false,
    val progressText: String = "",
    val groups: List<SimilarImageGroup> = emptyList(),
    val selectedFiles: Set<String> = emptySet()
)
