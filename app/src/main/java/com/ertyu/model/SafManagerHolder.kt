package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object SafManagerHolder {
    val visible = MutableStateFlow(false)
}
