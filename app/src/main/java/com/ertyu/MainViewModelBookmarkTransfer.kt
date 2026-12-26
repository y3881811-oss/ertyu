package com.ertyu

import android.net.Uri
import com.ertyu.engine.BookmarkStore
import com.ertyu.engine.BookmarkTransfer
import com.ertyu.model.BookmarkPanelState

fun MainViewModel.exportBookmarks() {
    val list = BookmarkStore.loadBookmarks(getApplication())
    if (list.isEmpty()) { showToast("没有书签可导出"); return }
    BookmarkTransfer.export(getApplication(), list)
        .onSuccess { showToast("已导出 ${list.size} 个书签：${it.name}") }
        .onFailure { showToast("导出失败：${it.message}") }
}

fun MainViewModel.importBookmarks(uri: Uri) {
    BookmarkTransfer.import(getApplication(), uri)
        .onSuccess { added ->
            _bookmarkPanelState.value = BookmarkPanelState(
                visible = true,
                sourceIsLeft = _bookmarkPanelState.value.sourceIsLeft,
                bookmarks = BookmarkStore.loadBookmarks(getApplication()),
                recents = BookmarkStore.loadRecents(getApplication()),
                showRecents = false
            )
            showToast(if (added > 0) "已导入 $added 个新书签" else "没有新书签（已存在的会跳过）")
        }
        .onFailure { showToast("导入失败：${it.message}") }
}
