package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ImageBatchEngine
import com.ertyu.model.FileItem
import com.ertyu.model.ImageBatchHolder
import com.ertyu.model.ImageBatchState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun MainViewModel.openBatchImage(items: List<FileItem>) {
    val imgs = items.filter { !it.isDirectory && ImageBatchEngine.isImage(it.name) }
    if (imgs.isEmpty()) {
        showToast("选中的项目里没有图片")
        return
    }
    ImageBatchHolder.state.value = ImageBatchState(
        visible = true,
        paths = imgs.map { it.path },
        total = imgs.size
    )
}

fun MainViewModel.closeBatchImage() {
    ImageBatchHolder.state.value = ImageBatchState()
}

fun MainViewModel.runBatchImage(maxEdge: Int, format: String, quality: Int) {
    val state = ImageBatchHolder.state.value
    if (state.busy) return
    val outDir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        ImageBatchHolder.state.update { it.copy(busy = true, done = 0) }
        val files = state.paths.map(::File).filter { it.isFile }
        val r = ImageBatchEngine.process(files, ImageBatchEngine.Options(maxEdge, format, quality), outDir) { d, t, cur ->
            ImageBatchHolder.state.update { it.copy(done = d, total = t, current = cur) }
        }
        ImageBatchHolder.state.update { it.copy(busy = false, current = "") }
        r.onSuccess { (ok, fail) ->
            AppLogger.i("ImageBatch", "批量图片处理完成：成功 $ok，失败 $fail")
            showToast(if (fail == 0) "已处理 $ok 张图片" else "成功 $ok，失败 $fail")
            ImageBatchHolder.state.value = ImageBatchState()
            refresh(true)
        }.onFailure {
            showToast("处理失败：${it.message}")
        }
    }
}
