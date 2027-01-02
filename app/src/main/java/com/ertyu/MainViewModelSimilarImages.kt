package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.RecycleBinManager
import com.ertyu.engine.SimilarImageScanner
import com.ertyu.model.SimilarImageGroup
import com.ertyu.model.SimilarImageState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

val _similarImageState = MutableStateFlow(SimilarImageState())
val MainViewModel.similarImageState get() = _similarImageState

fun MainViewModel.startSimilarImageScan(rootDir: File) {
    _similarImageState.value = SimilarImageState(isScanning = true, progressText = "正在扫描图片…")
    viewModelScope.launch {
        val groups = ArrayList<SimilarImageGroup>()
        try {
            SimilarImageScanner.scan(rootDir) { scanned, total ->
                _similarImageState.update { it.copy(progressText = "已扫描 $scanned / $total 张图片…") }
            }.collect { g ->
                groups.add(SimilarImageGroup(g.hash, g.files))
                _similarImageState.update { it.copy(groups = groups.toList()) }
            }
        } catch (e: Exception) {
            _similarImageState.update { it.copy(progressText = "扫描失败：${e.message}") }
        }
        val empty = groups.isEmpty()
        _similarImageState.update {
            it.copy(isScanning = false, progressText = if (empty) "没有发现相似图片" else "扫描完成")
        }
        if (empty) showToast("没有发现相似图片")
    }
}

fun MainViewModel.closeSimilarImageScan() {
    _similarImageState.value = SimilarImageState()
}

fun MainViewModel.toggleSimilarImageSelection(path: String) {
    _similarImageState.update {
        val set = it.selectedFiles.toMutableSet()
        if (!set.add(path)) set.remove(path)
        it.copy(selectedFiles = set)
    }
}

/** 每组保留一张（largest 最大 / newest 最新 / smallest 最小 / oldest 最旧），其余选中 */
fun MainViewModel.selectSimilarImageStrategy(strategy: String) {
    val groups = _similarImageState.value.groups
    val selected = mutableSetOf<String>()
    groups.forEach { group ->
        val keeper = when (strategy) {
            "largest" -> group.files.maxByOrNull { it.length() }
            "newest" -> group.files.maxByOrNull { it.lastModified() }
            "smallest" -> group.files.minByOrNull { it.length() }
            "oldest" -> group.files.minByOrNull { it.lastModified() }
            else -> null
        }
        group.files.forEach { f ->
            if (f.absolutePath != keeper?.absolutePath) selected.add(f.absolutePath)
        }
    }
    _similarImageState.update { it.copy(selectedFiles = selected) }
    val label = when (strategy) {
        "largest" -> "保留最大"
        "newest" -> "保留最新"
        "smallest" -> "保留最小"
        else -> "保留最旧"
    }
    showToast("已按「$label」选中 ${selected.size} 项")
}

fun MainViewModel.deleteSelectedSimilarImages() {
    val state = _similarImageState.value
    if (state.selectedFiles.isEmpty()) {
        showToast("请先勾选要删除的图片")
        return
    }
    val useRecycle = _settingsState.value.useRecycleBin
    viewModelScope.launch {
        var trash = 0
        var deleted = 0
        var failed = 0
        state.selectedFiles.forEach { path ->
            val f = File(path)
            if (!f.exists()) return@forEach
            val ok = if (useRecycle && RecycleBinManager.moveToTrash(getApplication(), f, false, f.length())) {
                trash++
                true
            } else if (f.delete()) {
                deleted++
                true
            } else false
            if (!ok) failed++
        }
        _similarImageState.update { st ->
            val remaining = st.groups.map { g ->
                SimilarImageGroup(g.hash, g.files.filter { it.exists() })
            }.filter { it.files.size >= 2 }
            st.copy(selectedFiles = emptySet(), groups = remaining)
        }
        showToast(
            buildString {
                if (trash > 0) append("已移入回收站 $trash 项")
                if (deleted > 0) {
                    if (isNotEmpty()) append("，")
                    append("已删除 $deleted 项")
                }
                if (failed > 0) {
                    if (isNotEmpty()) append("，")
                    append("失败 $failed 项")
                }
            }
        )
        refresh(true)
        refresh(false)
    }
}
