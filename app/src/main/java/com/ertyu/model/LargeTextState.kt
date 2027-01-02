package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class LargeTextState(
    val visible: Boolean = false,
    val fileName: String = "",
    val path: String = "",
    val totalBytes: Long = 0L,
    val text: String = "",
    val truncated: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val item: FileItem? = null,
    // 分页（大文本只读查看器）：一次只把一页内容解码进内存
    val pageIndex: Int = 0,
    val pageCount: Int = 0,     // 0 = 还没翻到末尾，总页数未知
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val charsetName: String = ""
)

object LargeTextHolder {
    val state = MutableStateFlow(LargeTextState())
}
