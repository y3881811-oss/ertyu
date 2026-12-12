package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.DexAnalyzer
import com.ertyu.model.ApkToolsState
import com.ertyu.model.DexAnalysisHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private fun MainViewModel.dexApk(): String = ApkToolsState.dexViewerState.value.apkPath

fun MainViewModel.openDexTool(tool: String) {
    val apk = dexApk()
    if (apk.isBlank()) {
        showToast("请先从 APK 里打开一个 DEX")
        return
    }
    val dexes = DexAnalyzer.listDexFiles(File(apk))
    val first = ApkToolsState.dexViewerState.value.dexName.ifBlank { dexes.firstOrNull().orEmpty() }
    DexAnalysisHolder.state.value = com.ertyu.model.DexAnalysisState(
        tool = tool, dexFiles = dexes, dexName = first
    )
    if (tool == "stats") runDexStats()
}

fun MainViewModel.closeDexTool() {
    DexAnalysisHolder.state.value = com.ertyu.model.DexAnalysisState()
}

fun MainViewModel.setDexToolDex(name: String) {
    DexAnalysisHolder.state.update { it.copy(dexName = name, stats = null, detail = null) }
    if (DexAnalysisHolder.state.value.tool == "stats") runDexStats()
}

fun MainViewModel.runDexStats() {
    val st = DexAnalysisHolder.state.value
    val apk = dexApk()
    if (apk.isBlank() || st.dexName.isBlank()) return
    DexAnalysisHolder.state.update { it.copy(busy = true, error = null) }
    viewModelScope.launch {
        val r = DexAnalyzer.stats(File(apk), st.dexName)
        r.onSuccess { s -> DexAnalysisHolder.state.update { it.copy(stats = s, busy = false) } }
            .onFailure { e -> DexAnalysisHolder.state.update { it.copy(error = e.message, busy = false) } }
    }
}

fun MainViewModel.showDexClassDetail(type: String) {
    val st = DexAnalysisHolder.state.value
    val apk = dexApk()
    DexAnalysisHolder.state.update { it.copy(tool = "class", busy = true, error = null) }
    viewModelScope.launch {
        val r = DexAnalyzer.classDetail(File(apk), st.dexName, type)
        r.onSuccess { d -> DexAnalysisHolder.state.update { it.copy(detail = d, busy = false) } }
            .onFailure { e -> DexAnalysisHolder.state.update { it.copy(error = e.message, busy = false) } }
    }
}

fun MainViewModel.runDexStringSearch(q: String) {
    val st = DexAnalysisHolder.state.value
    val apk = dexApk()
    DexAnalysisHolder.state.update { it.copy(query = q, busy = true, error = null) }
    viewModelScope.launch {
        val r = DexAnalyzer.searchStrings(File(apk), st.dexName, q)
        r.onSuccess { hits -> DexAnalysisHolder.state.update { it.copy(stringHits = hits, busy = false) } }
            .onFailure { e -> DexAnalysisHolder.state.update { it.copy(error = e.message, busy = false) } }
    }
}

fun MainViewModel.runDexXref(q: String) {
    val st = DexAnalysisHolder.state.value
    val apk = dexApk()
    DexAnalysisHolder.state.update { it.copy(query = q, busy = true, error = null) }
    viewModelScope.launch {
        val r = DexAnalyzer.xrefMethod(File(apk), st.dexName, q)
        r.onSuccess { hits -> DexAnalysisHolder.state.update { it.copy(xrefHits = hits, busy = false) } }
            .onFailure { e -> DexAnalysisHolder.state.update { it.copy(error = e.message, busy = false) } }
    }
}

fun MainViewModel.runDexHierarchy(type: String) {
    val st = DexAnalysisHolder.state.value
    val apk = dexApk()
    DexAnalysisHolder.state.update { it.copy(busy = true, error = null) }
    viewModelScope.launch {
        val r = DexAnalyzer.hierarchy(File(apk), st.dexName, type)
        r.onSuccess { h -> DexAnalysisHolder.state.update { it.copy(hierarchy = h, busy = false) } }
            .onFailure { e -> DexAnalysisHolder.state.update { it.copy(error = e.message, busy = false) } }
    }
}

fun MainViewModel.exportDexClassList() {
    val st = DexAnalysisHolder.state.value
    val cls = com.ertyu.model.ApkToolsState.dexViewerState.value.classes
    if (cls.isEmpty()) return
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        val f = File(dir, st.dexName.removeSuffix(".dex") + "_classes.txt")
        runCatching { f.writeText(cls.joinToString("\n")) }
            .onSuccess { showToast("已导出 ${cls.size} 个类名") }
            .onFailure { showToast("导出失败：${it.message}") }
    }
}
