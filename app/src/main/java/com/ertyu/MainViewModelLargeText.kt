package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.TextFilePager
import com.ertyu.model.FileItem
import com.ertyu.model.LargeTextHolder
import com.ertyu.model.LargeTextState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 编辑器一次最多加载 2MB；超过就改走 sora 大文本编辑器（≤24MB）或分页只读查看（>24MB） */
internal const val LARGE_TEXT_EDIT_LIMIT = 2L * 1024 * 1024
private const val LARGE_TEXT_PAGE_BYTES = 256 * 1024

/** 分页查看器当前会话（Pager 不放进 StateFlow） */
object LargeTextPreviewSession {
    @Volatile var pager: TextFilePager? = null
}

fun MainViewModel.openLargeTextPreview(item: FileItem) {
    val file = File(item.path)
    val total = if (item.uri.scheme == "file") file.length() else item.size
    LargeTextPreviewSession.pager = null
    LargeTextHolder.state.value = LargeTextState(
        visible = true, fileName = item.name, path = item.path,
        totalBytes = total, loading = true, item = item
    )
    if (item.uri.scheme != "file" || !file.isFile) {
        LargeTextHolder.state.value = LargeTextState(
            visible = true, fileName = item.name, path = item.path, totalBytes = total,
            loading = false, error = "这个位置的文件过大，无法预览。请用「用其他应用打开」查看。",
            item = item
        )
        return
    }
    loadLargeTextPage(item, 0)
}

private fun MainViewModel.loadLargeTextPage(item: FileItem, index: Int) {
    viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            try {
                val pager = LargeTextPreviewSession.pager
                    ?: TextFilePager(File(item.path), LARGE_TEXT_PAGE_BYTES).also {
                        LargeTextPreviewSession.pager = it
                    }
                Pair(pager.readPage(index), pager)
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Throwable) {
                null
            }
        }
        val page = result?.first
        if (page == null) {
            LargeTextHolder.state.update {
                it.copy(loading = false, error = "读取失败（文件不可用或内存不足）")
            }
        } else {
            LargeTextHolder.state.update {
                it.copy(
                    loading = false,
                    error = null,
                    text = page.lines.joinToString("\n"),
                    pageIndex = page.index,
                    pageCount = page.totalPages ?: 0,
                    hasPrev = page.hasPrev,
                    hasNext = page.hasNext,
                    truncated = page.hasNext,
                    charsetName = result.second.charset.name()
                )
            }
        }
    }
}

fun MainViewModel.largeTextNextPage() {
    val st = LargeTextHolder.state.value
    if (st.loading || !st.hasNext) return
    val item = st.item ?: return
    LargeTextHolder.state.update { it.copy(loading = true) }
    loadLargeTextPage(item, st.pageIndex + 1)
}

fun MainViewModel.largeTextPrevPage() {
    val st = LargeTextHolder.state.value
    if (st.loading || !st.hasPrev) return
    val item = st.item ?: return
    LargeTextHolder.state.update { it.copy(loading = true) }
    loadLargeTextPage(item, st.pageIndex - 1)
}

fun MainViewModel.closeLargeTextPreview() {
    LargeTextPreviewSession.pager = null
    LargeTextHolder.state.value = LargeTextState()
}
