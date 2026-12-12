package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 作为文件选择器被调用时：点击文件即回传并关闭 */
object PickerState {
    val active = MutableStateFlow(false)
    var allowMultiple: Boolean = false
}
