package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ImageTransformEngine
import com.ertyu.model.FileItem
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.transformImage(item: FileItem, op: ImageTransformEngine.Op) {
    val f = File(item.path)
    viewModelScope.launch {
        val r = ImageTransformEngine.apply(f, op)
        r.onSuccess {
            showToast("图片已变换")
            // 刷新查看器：重新打开同一路径
            openInImageViewer(item)
        }.onFailure { showToast("变换失败：${it.message}") }
    }
}
