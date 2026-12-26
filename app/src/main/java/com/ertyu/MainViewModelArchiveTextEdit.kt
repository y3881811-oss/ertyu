package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ArchiveBrowser
import com.ertyu.engine.EncryptedTextEditor
import com.ertyu.engine.ZipTextEditor
import com.ertyu.model.ArchiveTextEditHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** 包内文本文件编辑 ViewModel 扩展（独立新文件） */
fun MainViewModel.openArchiveTextEdit(entry: com.ertyu.model.ArchiveEntry) {
    val state = ArchiveViewerStateHolder.state.value
    val archive = File(state.archivePath)
    val isZip = ZipTextEditor.supports(archive)
    val isEncryptedSupported = EncryptedTextEditor.supports(archive)
    if (!isZip && !isEncryptedSupported) {
        showToast("该格式不支持包内编辑文本"); return
    }
    if (!ZipTextEditor.isTextEntry(entry.path)) {
        showToast("这个文件类型不适合文本编辑"); return
    }
    val password = state.archivePassword
    // 只有带密码浏览的加密包才走加密编辑器；普通 ZIP 仍走 ZipTextEditor，避免把普通包重写成加密包
    val encryptedMode = !password.isNullOrEmpty() && isEncryptedSupported
    viewModelScope.launch {
        ArchiveTextEditHolder.state.update { it.copy(visible = true, busy = true, error = null) }
        val result = if (encryptedMode) {
            EncryptedTextEditor.readText(archive, entry.path, password)
        } else {
            ZipTextEditor.readText(archive, entry.path)?.let { Result.success(it) }
                ?: Result.failure(IllegalStateException("读取失败，可能不是 UTF-8 文本"))
        }
        result.onSuccess { text ->
            ArchiveTextEditHolder.state.update {
                it.copy(
                    visible = true, busy = false, error = null,
                    archivePath = state.archivePath, entryPath = entry.path,
                    encrypted = encryptedMode, password = password, text = text
                )
            }
        }.onFailure { e ->
            val msg = if (e.message == "PASSWORD_REQUIRED") "密码错误，请重新输入压缩包密码"
                      else "读取失败，可能不是 UTF-8 文本"
            ArchiveTextEditHolder.state.update {
                it.copy(visible = false, busy = false, error = msg)
            }
            showToast(msg)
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
        val r = if (s.encrypted) {
            EncryptedTextEditor.writeText(archive, s.entryPath, s.text, s.password)
        } else {
            ZipTextEditor.writeText(archive, s.entryPath, s.text)
        }
        r.onSuccess {
            AppLogger.i("ArchiveTextEdit", "已保存包内文本 ${s.entryPath}")
            closeArchiveTextEdit()
            showToast("已保存到压缩包")
            ArchiveBrowser.list(archive, s.password).onSuccess { list ->
                ArchiveViewerStateHolder.state.update { it.copy(entries = list, isLoading = false, error = null) }
            }
        }.onFailure { e ->
            val msg = if (e.message == "PASSWORD_REQUIRED") "密码错误，保存失败" else (e.message ?: "保存失败")
            ArchiveTextEditHolder.state.update { it.copy(busy = false, error = msg) }
            showToast("保存失败：$msg")
        }
    }
}
