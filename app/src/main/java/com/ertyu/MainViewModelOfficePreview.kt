package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.OfficeTextExtractor
import com.ertyu.model.FileItem
import com.ertyu.model.OfficePreviewHolder
import com.ertyu.model.OfficePreviewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 打开内置 Office 文本预览（docx / xlsx / pptx） */
fun MainViewModel.openOfficePreview(item: FileItem) {
    val file = File(item.path)
    OfficePreviewHolder.state.value = OfficePreviewState(
        visible = true, fileName = item.name, loading = true
    )
    viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            try {
                OfficeTextExtractor.extract(file)
            } catch (_: Exception) {
                null
            }
        }
        OfficePreviewHolder.state.value = OfficePreviewState(
            visible = true,
            fileName = item.name,
            kind = res?.kind.orEmpty(),
            text = res?.text.orEmpty(),
            loading = false,
            error = if (res == null) "无法解析这个文档（可能已加密、损坏，或格式暂不支持）" else null
        )
    }
}

fun MainViewModel.closeOfficePreview() {
    OfficePreviewHolder.state.value = OfficePreviewState()
}
