package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.FeatureEngines
import com.ertyu.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

val _contentSearchState = MutableStateFlow(ContentSearchState())
val MainViewModel.contentSearchState get() = _contentSearchState

val _duplicateScanState = MutableStateFlow(DuplicateScanState())
val MainViewModel.duplicateScanState get() = _duplicateScanState

fun MainViewModel.startContentSearch(rootDir: File, keyword: String) {
    if (keyword.isBlank()) return
    _contentSearchState.value = ContentSearchState(isSearching = true, query = keyword)
    viewModelScope.launch {
        val results = mutableListOf<ContentSearchResult>()
        FeatureEngines.searchContent(rootDir, keyword).collect { (file, lineInfo) ->
            results.add(ContentSearchResult(file, lineInfo.first, lineInfo.second))
            _contentSearchState.update { it.copy(results = results.toList()) }
        }
        _contentSearchState.update { it.copy(isSearching = false) }
    }
}
fun MainViewModel.closeContentSearch() { _contentSearchState.value = ContentSearchState() }

fun MainViewModel.startDuplicateScan(rootDir: File) {
    _duplicateScanState.value = DuplicateScanState(isScanning = true, progressText = "正在扫描...")
    viewModelScope.launch {
        val groups = mutableListOf<DuplicateGroup>()
        FeatureEngines.scanDuplicates(rootDir).collect { (hash, files) ->
            groups.add(DuplicateGroup(hash, files))
            _duplicateScanState.update { it.copy(groups = groups.toList()) }
        }
        _duplicateScanState.update { it.copy(isScanning = false, progressText = "扫描完成") }
    }
}
fun MainViewModel.toggleDuplicateSelection(path: String) {
    _duplicateScanState.update {
        val newSet = it.selectedFiles.toMutableSet()
        if (!newSet.add(path)) newSet.remove(path)
        it.copy(selectedFiles = newSet)
    }
}
fun MainViewModel.deleteSelectedDuplicates() {
    val state = _duplicateScanState.value
    viewModelScope.launch {
        state.selectedFiles.forEach { path ->
            val f = File(path)
            if (f.exists()) f.delete()
        }
        _duplicateScanState.update { it.copy(selectedFiles = emptySet(), groups = emptyList(), progressText = "已清理完毕") }
    }
}
/** 重复文件：每组保留一个，其余选中（策略：最新 / 最大） */
fun MainViewModel.selectDuplicateStrategy(strategy: String) {
    val groups = _duplicateScanState.value.groups
    val selected = mutableSetOf<String>()
    groups.forEach { group ->
        val keeper = when (strategy) {
            "newest" -> group.files.maxByOrNull { it.lastModified() }
            "largest" -> group.files.maxByOrNull { it.length() }
            "oldest" -> group.files.minByOrNull { it.lastModified() }
            else -> null
        }
        group.files.forEach { f ->
            if (f.absolutePath != keeper?.absolutePath) selected.add(f.absolutePath)
        }
    }
    _duplicateScanState.update { it.copy(selectedFiles = selected) }
    showToast("已按「${when (strategy) { "newest" -> "保留最新"; "largest" -> "保留最大"; else -> "保留最旧" }}」选中 ${selected.size} 项")
}

fun MainViewModel.closeDuplicateScan() { _duplicateScanState.value = DuplicateScanState() }

fun MainViewModel.renameByExif(isLeft: Boolean, item: FileItem) {
    val file = File(item.path)
    val newName = FeatureEngines.generateExifRename(file)
    if (newName != null) {
        rename(isLeft, item, newName)
        _toast.value = "已重命名为: $newName"
    } else {
        _toast.value = "无法读取 EXIF 时间"
    }
}

fun MainViewModel.replaceInSearchResults(from: String, to: String, onDone: (String) -> Unit) {
    val results = _contentSearchState.value.results
    if (results.isEmpty() || from.isBlank()) {
        showToast("没有搜索结果或替换内容为空")
        return
    }
    viewModelScope.launch {
        val files = results.map { it.file }.toSet()
        val r = com.ertyu.engine.ContentReplacer.replace(files, from, to) { done, total ->
            _contentSearchState.update { it.copy() }
        }
        r.onSuccess { res ->
            val msg = "替换完成：${res.replacedFiles} 个文件，${res.occurrences} 处" +
                if (res.failed > 0) "，失败 ${res.failed}" else ""
            showToast(msg)
            onDone(msg)
            // 重新搜索刷新结果
            val kw = _contentSearchState.value.query
            if (kw.isNotBlank()) startContentSearch(
                java.io.File(_contentSearchState.value.results.firstOrNull()?.file?.parent ?: "/storage/emulated/0"),
                kw
            )
        }.onFailure {
            showToast("替换失败：${it.message}")
        }
    }
}

fun MainViewModel.exportSearchResults() {
    val results = _searchState.value.results
    if (results.isEmpty()) { showToast("没有结果可导出"); return }
    val dir = leftPanel.value.currentUri?.path?.let(::File)
        ?: File("/storage/emulated/0")
    viewModelScope.launch {
        val out = File(dir, "EYU_Search_${System.currentTimeMillis()}.txt")
        val lines = listOf("# EYU 搜索结果：${_searchState.value.query}") +
            results.map { "${it.path}\t${it.sizeText}\t${it.lastModifiedText}" }
        runCatching { out.writeText(lines.joinToString("\n"), Charsets.UTF_8) }
            .onSuccess { showToast("已导出 ${results.size} 条结果") }
            .onFailure { showToast("导出失败：${it.message}") }
    }
}

fun MainViewModel.exportCompareReport() {
    val state = com.ertyu.model.DirCompareHolder.state.value
    if (state.entries.isEmpty()) { showToast("没有对比结果可导出"); return }
    val dir = leftPanel.value.currentUri?.path?.let(::File)
        ?: File("/storage/emulated/0")
    viewModelScope.launch {
        val out = File(dir, "EYU_Compare_${System.currentTimeMillis()}.csv")
        val e = com.ertyu.engine.ReportExporter
        val lines = listOf("类型,相对路径,左大小,右大小,左时间,右时间") +
            state.entries.map { d ->
                listOf(d.kind.name, d.relPath, d.leftSize.toString(), d.rightSize.toString(),
                    d.leftTime.toString(), d.rightTime.toString()).joinToString(",") { e.csvEscape(it) }
            }
        runCatching { out.writeText(lines.joinToString("\n"), Charsets.UTF_8) }
            .onSuccess { showToast("已导出 ${state.entries.size} 条差异") }
            .onFailure { showToast("导出失败：${it.message}") }
    }
}
