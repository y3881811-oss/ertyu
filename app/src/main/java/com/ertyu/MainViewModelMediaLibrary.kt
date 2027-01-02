package com.ertyu

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.MediaLibrary
import com.ertyu.model.MediaLibraryHolder
import com.ertyu.model.MediaLibraryState
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** 打开全局媒体库（默认图片） */
fun MainViewModel.openMediaLibrary() {
    MediaLibraryHolder.state.value = MediaLibraryState(
        visible = true,
        kind = MediaLibrary.Kind.IMAGES,
        loading = true
    )
    loadMediaLibrary(MediaLibrary.Kind.IMAGES)
}

fun MainViewModel.closeMediaLibrary() {
    MediaLibraryHolder.state.value = MediaLibraryState()
}

fun MainViewModel.selectMediaLibraryKind(kind: MediaLibrary.Kind) {
    if (MediaLibraryHolder.state.value.kind == kind && MediaLibraryHolder.state.value.items.isNotEmpty()) return
    MediaLibraryHolder.state.update {
        it.copy(kind = kind, items = emptyList(), loading = true, error = null)
    }
    loadMediaLibrary(kind)
}

private fun MainViewModel.loadMediaLibrary(kind: MediaLibrary.Kind) {
    viewModelScope.launch {
        val items = try {
            MediaLibrary.load(getApplication(), kind)
        } catch (_: Exception) {
            emptyList()
        }
        MediaLibraryHolder.state.update {
            if (it.kind == kind) it.copy(items = items, loading = false) else it
        }
    }
}

/** 在文件中定位：在左面板打开该项所在目录 */
fun MainViewModel.locateMediaItem(item: MediaLibrary.MediaItem) {
    val path = item.path
    if (path.isBlank()) {
        showToast("无法获取文件路径")
        return
    }
    val parent = File(path).parentFile
    if (parent == null || !parent.isDirectory) {
        showToast("原文件夹不可用：$path")
        return
    }
    closeMediaLibrary()
    openDirectory(true, Uri.fromFile(parent))
    showToast("已定位到 ${parent.name}")
}

/** 用系统/其他应用打开该媒体 */
fun MainViewModel.openMediaItemWithSystem(item: MediaLibrary.MediaItem) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, item.mime.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        getApplication<android.app.Application>().startActivity(intent)
    } catch (e: Exception) {
        showToast("没有可以打开它的应用：${e.message}")
    }
}
