package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class ApkEditState(
    val busy: Boolean = false,
    val message: String = "",
    val lastModifiedApk: String = ""
)

object ApkEditHolder { val state = MutableStateFlow(ApkEditState()) }
