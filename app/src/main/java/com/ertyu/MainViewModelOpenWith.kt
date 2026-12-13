package com.ertyu

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ArchiveTester
import com.ertyu.engine.OpenWithHelper
import com.ertyu.engine.OpenTarget
import com.ertyu.model.FileItem
import com.ertyu.model.TestState
import com.ertyu.model.TestStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

val _openWithState = MutableStateFlow<List<OpenTarget>>(emptyList())
val MainViewModel.openWithTargets get() = _openWithState

fun MainViewModel.showOpenWith(item: FileItem) {
    OpenWithHolder.target.value = item
    val ctx = getApplication<Application>()
    val file = File(item.path)
    _openWithState.value = OpenWithHelper.targets(ctx, file)
    if (_openWithState.value.isEmpty()) {
        OpenWithHolder.target.value = null
        showToast("没有找到能打开该文件的应用")
    }
}

fun MainViewModel.launchOpenWith(item: FileItem, target: OpenTarget) {
    val ctx = getApplication<Application>()
    try {
        OpenWithHelper.openWith(ctx, File(item.path), target)
    } catch (e: Exception) {
        showToast("打开失败：${e.message}")
    }
    _openWithState.value = emptyList()
}

fun MainViewModel.closeOpenWith() {
    OpenWithHolder.target.value = null
    _openWithState.value = emptyList()
}

fun MainViewModel.shareFiles(items: List<FileItem>) {
    if (items.isEmpty()) return
    val ctx = getApplication<Application>()
    try {
        OpenWithHelper.share(ctx, items.map { File(it.path) })
    } catch (e: Exception) {
        showToast("分享失败：${e.message}")
    }
}

fun MainViewModel.testArchive(item: FileItem) {
    val file = File(item.path)
    TestStateHolder.state.value = TestState(visible = true, name = item.name, testing = true)
    viewModelScope.launch {
        val r = ArchiveTester.test(file)
        TestStateHolder.state.update {
            it.copy(
                testing = false,
                ok = r.ok,
                message = r.message,
                entries = r.entries
            )
        }
        AppLogger.i("ArchiveTest", "${item.name}: ${r.message}")
    }
}

fun MainViewModel.closeTestDialog() {
    TestStateHolder.state.value = TestState()
}
