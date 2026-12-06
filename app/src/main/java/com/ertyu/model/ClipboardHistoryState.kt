package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object ClipboardHistoryHolder {
    val visible = MutableStateFlow(false)
}
