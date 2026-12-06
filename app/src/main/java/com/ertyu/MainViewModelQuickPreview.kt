package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.TextCodec
import com.ertyu.model.FileItem
import com.ertyu.model.QuickPreviewHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun MainViewModel.openQuickPreview(item: FileItem) {
    val f = File(item.path)
    val imgExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")
    val isImage = item.name.substringAfterLast('.', "").lowercase() in imgExts
    if (isImage) {
        QuickPreviewHolder.state.value = com.ertyu.model.QuickPreviewState(
            visible = true, title = item.name, imagePath = f.absolutePath
        )
        return
    }
    QuickPreviewHolder.state.value = com.ertyu.model.QuickPreviewState(
        visible = true, title = item.name, lines = listOf("读取中…")
    )
    viewModelScope.launch {
        val lines = withContext(Dispatchers.IO) {
            try {
                val text = TextCodec.read(f) ?: return@withContext listOf("无法读取文本")
                text.lineSequence().take(30).toList()
            } catch (_: Exception) {
                listOf("无法读取内容")
            }
        }
        QuickPreviewHolder.state.update { it.copy(lines = lines) }
    }
}

fun MainViewModel.closeQuickPreview() {
    QuickPreviewHolder.state.value = com.ertyu.model.QuickPreviewState()
}
