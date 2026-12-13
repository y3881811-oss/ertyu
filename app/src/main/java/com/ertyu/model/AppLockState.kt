package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class AppLockState(
    val locked: Boolean = false,
    val error: String? = null
)

object AppLockHolder {
    val state = MutableStateFlow(AppLockState())
}
