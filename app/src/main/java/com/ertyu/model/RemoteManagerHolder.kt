package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object RemoteManagerHolder {
    val visible = MutableStateFlow(false)
}
