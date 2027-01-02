package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object ExternalStorageHolder {
    val visible = MutableStateFlow(false)
}
