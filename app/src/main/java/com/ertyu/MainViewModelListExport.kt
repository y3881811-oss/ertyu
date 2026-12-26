package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ListExporter
import kotlinx.coroutines.launch
import java.io.File

/** 导出当前面板列表为 CSV / HTML 到左面板当前目录 */
fun MainViewModel.exportCurrentList(isLeft: Boolean, format: ListExporter.Format) {
    val items = flowOf(isLeft).value.items
    if (items.isEmpty()) { showToast("列表为空，无可导出内容"); return }
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: File("/storage/emulated/0")
    viewModelScope.launch {
        ListExporter.export(items, dir, format)
            .onSuccess { showToast("已导出 ${items.size} 项：${it.name}") }
            .onFailure { showToast("导出失败：${it.message}") }
    }
}
