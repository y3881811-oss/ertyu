package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 批量复制到多个目标目录（独立新文件）。
 * 一次选择多个源文件，再输入 / 添加多个目标目录，确认后把每个源复制到每个目标。
 */
data class MultiTargetCopyState(
    val visible: Boolean = false,
    val sources: List<String> = emptyList(),
    val targets: List<String> = emptyList(),
    val error: String? = null,
    val busy: Boolean = false
)

object MultiTargetCopyHolder {
    val state = MutableStateFlow(MultiTargetCopyState())
}
