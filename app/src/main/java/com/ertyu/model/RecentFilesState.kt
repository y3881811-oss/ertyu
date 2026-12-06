package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object RecentFilesHolder {
    val visible = MutableStateFlow(false)
}
