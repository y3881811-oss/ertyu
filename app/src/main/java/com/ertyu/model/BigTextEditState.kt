package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 超大文本分页编辑状态（只存当前页文本与标量，不存全文） */
data class BigTextEditState(
    val visible: Boolean = false,
    val fileName: String = "",
    val path: String = "",
    val totalBytes: Long = 0L,
    val loading: Boolean = false,
    val error: String? = null,
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val pageText: String = "",
    val dirty: Boolean = false,
    val editedCount: Int = 0,
    val saving: Boolean = false,
    val charsetName: String = "",
    val version: Int = 0,
    val item: FileItem? = null
)

object BigTextEditHolder {
    val state = MutableStateFlow(BigTextEditState())
}
