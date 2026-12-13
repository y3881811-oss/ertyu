package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ArchiveBrowser
import com.ertyu.engine.ZipTextEditor
import com.ertyu.model.ArchiveTextEditHolder
import com.ertyu.model.ArchiveViewerStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 包内文本文件编辑 ViewModel 扩展（独立新文件） */
fun MainViewModel.openArchiveTextEdit(entry: com.ertyu.model.ArchiveEntry) {
    val state = ArchiveViewerStateHolder.state.value
    val archive = File(state.archivePath)
    if (!ZipTextEditor.supports(archive)) { showToast("目前只支持 ZIP 包内编辑文本"); return }
    if (!ZipTextEditor.isTextEntry(entry.path)) { showToast("这个文件类型不适合文本编辑"); return }
    viewModelScope.launch {
        ArchiveTextEditHolder.state.update { it.copy(visible = true, busy = true, error = null) }
        val text = withContext(Dispatchers.IO) { ZipTextEditor.readText(archive, entry.path) }
        if (text == null) {
            ArchiveTextEditHolder.state.update {
                it.copy(visible = false, busy = false, error = "读取失败，可能不是 UTF-8 文本")
            }
            showToast("读取失败，可能不是 UTF-8 文本")
        } else {
            ArchiveTextEditHolder.state.update {
                it.copy(
                    visible = true, busy = false, error = null,
                    archivePath = state.archivePath, entryPath = entry.path, text = text
                )
            }
        }
    }
}

fun MainViewModel.closeArchiveTextEdit() {
    ArchiveTextEditHolder.state.value = com.ertyu.model.ArchiveTextEditState()
}

fun MainViewModel.updateArchiveTextEdit(text: String) {
    ArchiveTextEditHolder.state.update { it.copy(text = text, error = null) }
}

fun MainViewModel.saveArchiveTextEdit() {
    val s = ArchiveTextEditHolder.state.value
    if (s.busy) return
    val archive = File(s.archivePath)
    viewModelScope.launch {
        ArchiveTextEditHolder.state.update { it.copy(busy = true, error = null) }
        val r = ZipTextEditor.writeText(archive, s.entryPath, s.text)
        r.onSuccess {
            AppLogger.i("ArchiveTextEdit", "已保存包内文本 ${s.entryPath}")
            closeArchiveTextEdit()
            showToast("已保存到压缩包")
            ArchiveBrowser.list(archive).onSuccess { list ->
                ArchiveViewerStateHolder.state.update { it.copy(entries = list, isLoading = false, error = null) }
            }
        }.onFailure { e ->
            ArchiveTextEditHolder.state.update { it.copy(busy = false, error = e.message ?: "保存失败") }
            showToast("保存失败：${e.message}")
        }
    }
}
