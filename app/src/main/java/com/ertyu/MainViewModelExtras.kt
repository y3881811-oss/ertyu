package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ColorLabelStore
import com.ertyu.engine.PinnedFolderStore
import com.ertyu.engine.TimeStampEditor
import com.ertyu.model.BatchTimeHolder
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


fun MainViewModel.openBatchTime(items: List<FileItem>) {
    BatchTimeHolder.state.value = com.ertyu.model.BatchTimeState(
        visible = true, paths = items.map { it.path }, total = items.size
    )
}

fun MainViewModel.closeBatchTime() {
    BatchTimeHolder.state.value = com.ertyu.model.BatchTimeState()
}

fun MainViewModel.applyBatchTime(modified: Long) {
    val st = BatchTimeHolder.state.value
    if (st.busy || modified <= 0) return
    viewModelScope.launch {
        BatchTimeHolder.state.update { it.copy(busy = true, done = 0) }
        var ok = 0
        st.paths.forEach { path ->
            val r = TimeStampEditor.apply(java.io.File(path), modified)
            if (r.isSuccess) ok++
            BatchTimeHolder.state.update { it.copy(done = it.done + 1) }
        }
        BatchTimeHolder.state.value = com.ertyu.model.BatchTimeState()
        showToast("已修改 $ok/${st.paths.size} 个文件的时间")
        refresh(true)
        refresh(false)
    }
}


fun MainViewModel.applyCaseConvert(items: List<FileItem>, mode: String) {
    viewModelScope.launch {
        var ok = 0
        var fail = 0
        val records = ArrayList<com.ertyu.engine.RenameRecord>()
        items.forEach { item ->
            val f = java.io.File(item.path)
            val dot = f.name.lastIndexOf('.')
            val (base, ext) = if (dot > 0) f.name.substring(0, dot) to f.name.substring(dot) else f.name to ""
            val newBase = when (mode) {
                "upper" -> base.uppercase()
                "capital" -> base.replaceFirstChar { it.uppercase() }
                else -> base.lowercase()
            }
            if (newBase == base) return@forEach
            val dst = java.io.File(f.parentFile, newBase + ext)
            if (dst.exists()) { fail++; return@forEach }
            try {
                if (f.renameTo(dst)) {
                    ok++
                    records.add(com.ertyu.engine.RenameRecord(f.absolutePath, dst.absolutePath, System.currentTimeMillis()))
                } else fail++
            } catch (_: Exception) { fail++ }
        }
        if (records.isNotEmpty()) com.ertyu.engine.RenameHistoryStore.add(records)
        showToast("大小写转换完成：成功 $ok，失败 $fail（可在重命名历史里撤销）")
        refresh(true)
        refresh(false)
    }
}
