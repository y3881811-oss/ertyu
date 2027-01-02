package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.TextCodec
import com.ertyu.model.FileItem
import com.ertyu.model.LargeTextHolder
import com.ertyu.model.LargeTextState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 编辑器一次最多加载 2MB；超过就改为只读预览前 512KB（防止 OOM） */
internal const val LARGE_TEXT_EDIT_LIMIT = 2L * 1024 * 1024
private const val LARGE_TEXT_PREVIEW_BYTES = 512 * 1024

fun MainViewModel.openLargeTextPreview(item: FileItem) {
    val file = File(item.path)
    val total = if (item.uri.scheme == "file") file.length() else item.size
    LargeTextHolder.state.value = LargeTextState(
        visible = true,
        fileName = item.name,
        path = item.path,
        totalBytes = total,
        loading = true,
        item = item
    )
    viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            try {
                if (item.uri.scheme == "file" && file.isFile) {
                    TextCodec.readHead(file, LARGE_TEXT_PREVIEW_BYTES)
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            }
        }
        LargeTextHolder.state.value = if (res == null) {
            LargeTextState(
                visible = true,
                fileName = item.name,
                path = item.path,
                totalBytes = total,
                loading = false,
                error = "这个位置的文件过大，无法预览。请用「用其他应用打开」查看。",
                item = item
            )
        } else {
            LargeTextState(
                visible = true,
                fileName = item.name,
                path = item.path,
                totalBytes = total,
                text = res.first,
                truncated = res.second,
                loading = false,
                item = item
            )
        }
    }
}

fun MainViewModel.closeLargeTextPreview() {
    LargeTextHolder.state.value = LargeTextState()
}
