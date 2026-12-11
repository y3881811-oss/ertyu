package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ColorLabelStore
import com.ertyu.engine.PinnedFolderStore
import com.ertyu.engine.TimeStampEditor
import com.ertyu.model.FileItem
import com.ertyu.model.SyncScrollState
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun MainViewModel.togglePinned(item: FileItem) {
    PinnedFolderStore.toggle(item.path)
    showToast(if (PinnedFolderStore.isPinned(item.path)) "已置顶：${item.name}" else "已取消置顶：${item.name}")
    refresh(true)
    refresh(false)
}

fun MainViewModel.openTimeStampEditor(item: FileItem) {
    val f = java.io.File(item.path)
    com.ertyu.model.TimeEditHolder.target.value = item
    viewModelScope.launch {
        val t = TimeStampEditor.read(f)
        com.ertyu.model.TimeEditHolder.modified.value = t.modified
    }
}

fun MainViewModel.closeTimeStampEditor() {
    com.ertyu.model.TimeEditHolder.target.value = null
}

fun MainViewModel.applyTimeStamp(modified: Long) {
    val item = com.ertyu.model.TimeEditHolder.target.value ?: return
    viewModelScope.launch {
        val r = TimeStampEditor.apply(java.io.File(item.path), modified)
        r.onSuccess {
            showToast("已修改时间：${item.name}")
            com.ertyu.model.TimeEditHolder.target.value = null
            refresh(true)
            refresh(false)
        }.onFailure { showToast("修改失败：${it.message}") }
    }
}

fun MainViewModel.setColorLabel(items: List<FileItem>, name: String?) {
    items.forEach { ColorLabelStore.set(it.path, name) }
    showToast(if (name == null) "已清除颜色标签" else "已标记：${name}")
    refresh(true)
    refresh(false)
}

fun MainViewModel.toggleSyncScroll() {
    val next = !SyncScrollState.enabled.value
    SyncScrollState.enabled.value = next
    showToast(if (next) "双面板同步滚动：开" else "双面板同步滚动：关")
}
