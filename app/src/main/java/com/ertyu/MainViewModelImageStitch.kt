package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ImageStitchEngine
import com.ertyu.model.FileItem
import com.ertyu.model.ImageStitchHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openImageStitch(items: List<FileItem>) {
    val imgs = items.filter { !it.isDirectory &&
        it.name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "bmp") }
    if (imgs.size < 2) {
        showToast("请至少选择 2 张图片")
        return
    }
    ImageStitchHolder.state.value = com.ertyu.model.ImageStitchState(
        visible = true, paths = imgs.map { it.path }
    )
}

fun MainViewModel.closeImageStitch() {
    ImageStitchHolder.state.value = com.ertyu.model.ImageStitchState()
}

fun MainViewModel.runImageStitch(gap: Int) {
    val st = ImageStitchHolder.state.value
    if (st.busy) return
    val parent = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        ImageStitchHolder.state.update { it.copy(busy = true) }
        val out = File(parent, "长图_${System.currentTimeMillis()}.jpg")
        val r = ImageStitchEngine.stitch(st.paths.map(::File), out, gap)
        ImageStitchHolder.state.update { it.copy(busy = false) }
        r.onSuccess {
            showToast("长图已生成：${out.name}")
            ImageStitchHolder.state.value = com.ertyu.model.ImageStitchState()
            refresh(true)
        }.onFailure { showToast("拼接失败：${it.message}") }
    }
}
