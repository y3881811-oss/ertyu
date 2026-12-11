package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

object TimeEditHolder {
    val target = MutableStateFlow<FileItem?>(null)
    val modified = MutableStateFlow(0L)
}

object SyncScrollState {
    val enabled = MutableStateFlow(false)
}


object ColorPickerHolder {
    val items = MutableStateFlow<List<FileItem>>(emptyList())
}


/** 双面板同步滚动：记录驱动端的滚动比例 */
object SyncScrollBus {
    var driverIsLeft: Boolean = false
    var ratio: Float = 0f
}
