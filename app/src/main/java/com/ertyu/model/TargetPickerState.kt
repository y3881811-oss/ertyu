package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class TargetPickerState(
    val visible: Boolean = false,
    val title: String = "选择目标文件夹",
    val initialPath: String = "",
    val error: String? = null
)

/** 通用目标文件夹选择：复制/移动/解压等共用 */
object TargetPickerHolder {
    val state = MutableStateFlow(TargetPickerState())

    /** 本次选择要执行的动作：copy / move / extract */
    var action: String = ""
    var sourceUris: List<String> = emptyList()
}
