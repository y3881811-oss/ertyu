package com.ertyu

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ArchiveEngine
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.SplitEngine
import com.ertyu.model.ArchiveFormat
import com.ertyu.model.CompressSplitHolder
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openCompressSplit(items: List<FileItem>) {
    if (items.isEmpty()) return
    CompressSplitHolder.state.value = com.ertyu.model.CompressSplitState(
        visible = true, paths = items.map { it.path }
    )
}

fun MainViewModel.closeCompressSplit() {
    CompressSplitHolder.state.value = com.ertyu.model.CompressSplitState()
}

fun MainViewModel.runCompressSplit(partSizeMb: Int, deleteArchive: Boolean) {
    val st = CompressSplitHolder.state.value
    if (st.busy) return
    val parent = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        CompressSplitHolder.state.update { it.copy(busy = true, progressText = "正在压缩…") }
        val archive = File(parent, "分卷_${System.currentTimeMillis()}.zip")
        val sources = st.paths.map(::File).filter { it.exists() }
        val r = ArchiveEngine.compress(sources, archive, ArchiveFormat.ZIP)
        if (r.isFailure) {
            CompressSplitHolder.state.update { it.copy(busy = false) }
            showToast("压缩失败：${r.exceptionOrNull()?.message}")
            return@launch
        }
        CompressSplitHolder.state.update { it.copy(progressText = "正在分卷…") }
        val sr = SplitEngine.split(archive, partSizeMb.toLong() * 1024 * 1024)
        CompressSplitHolder.state.update { it.copy(busy = false) }
        sr.onSuccess { parts ->
            if (deleteArchive) archive.delete()
            showToast("已生成 ${parts.size} 个分卷")
            CompressSplitHolder.state.value = com.ertyu.model.CompressSplitState()
            refresh(true)
        }.onFailure {
            showToast("分卷失败：${it.message}")
        }
    }
}
