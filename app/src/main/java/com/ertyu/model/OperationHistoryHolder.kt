package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object OperationHistoryHolder {
    val visible = MutableStateFlow(false)
}
