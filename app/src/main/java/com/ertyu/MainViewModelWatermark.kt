package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.WatermarkEngine
import com.ertyu.model.FileItem
import com.ertyu.model.WatermarkHolder
import com.ertyu.model.WatermarkState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openWatermark(items: List<FileItem>) {
    val imageExts = setOf("jpg", "jpeg", "png", "webp", "bmp")
    val imgs = items.filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in imageExts }
    if (imgs.isEmpty()) {
        showToast("选中的项目里没有图片")
        return
    }
    WatermarkHolder.state.value = WatermarkState(
        visible = true, paths = imgs.map { it.path }, total = imgs.size
    )
}

fun MainViewModel.closeWatermark() {
    WatermarkHolder.state.value = WatermarkState()
}

fun MainViewModel.runWatermark(
    text: String, position: WatermarkEngine.Position, textSize: Float, alpha: Int
) {
    val st = WatermarkHolder.state.value
    if (st.busy) return
    val outDir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        WatermarkHolder.state.update { it.copy(busy = true, done = 0) }
        val opts = WatermarkEngine.Options(text, position, textSize, alpha)
        var ok = 0
        var fail = 0
        st.paths.forEachIndexed { i, path ->
            WatermarkHolder.state.update { it.copy(done = i) }
            val f = File(path)
            val r = WatermarkEngine.apply(f, outDir, opts)
            if (r.isSuccess) ok++ else fail++
        }
        WatermarkHolder.state.update { it.copy(busy = false, done = st.paths.size) }
        AppLogger.i("Watermark", "完成：成功 $ok，失败 $fail")
        showToast(if (fail == 0) "已加水印 $ok 张" else "成功 $ok，失败 $fail")
        WatermarkHolder.state.value = WatermarkState()
        refresh(true)
    }
}
