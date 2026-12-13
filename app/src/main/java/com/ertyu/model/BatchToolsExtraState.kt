package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class BatchTimeState(
    val visible: Boolean = false,
    val paths: List<String> = emptyList(),
    val busy: Boolean = false,
    val done: Int = 0,
    val total: Int = 0
)

object BatchTimeHolder { val state = MutableStateFlow(BatchTimeState()) }

/** 大小写转换：直接在现有重命名弹窗里加模式，复用一个标记 */
object CaseConvertHolder {
    val request = MutableStateFlow<List<FileItem>?>(null)
}
