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
    // APK 摘要：应用名/包名/版本/签名
    if (item.name.endsWith(".apk", true)) {
        QuickPreviewHolder.state.value = com.ertyu.model.QuickPreviewState(
            visible = true, title = item.name, lines = listOf("解析中…")
        )
        viewModelScope.launch {
            val lines = withContext(Dispatchers.IO) {
                try {
                    val info = com.ertyu.engine.ApkInspector.inspect(getApplication(), f).getOrThrow()
                    listOf(
                        "应用：${info.label}", "包名：${info.packageName}",
                        "版本：${info.versionName} (${info.versionCode})",
                        "权限：${info.permissions.size} 项",
                        "大小：${com.ertyu.engine.ItemSizeEngine.format(f.length())}"
                    )
                } catch (_: Exception) { listOf("APK 解析失败") }
            }
            QuickPreviewHolder.state.update { it.copy(lines = lines) }
        }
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
