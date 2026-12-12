package com.ertyu

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.DexDecompiler
import com.ertyu.model.ApkToolsState
import com.ertyu.model.DexSearchHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun MainViewModel.copySmaliToClipboard() {
    val st = ApkToolsState.dexViewerState.value
    if (st.smaliContent.isBlank()) return
    val ctx = getApplication<Application>()
    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("smali", st.smaliContent))
    showToast("已复制 smali 到剪贴板")
}

fun MainViewModel.exportSmaliClass() {
    val st = ApkToolsState.dexViewerState.value
    val cls = st.selectedClass ?: return
    if (st.smaliContent.isBlank()) return
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        val name = cls.removePrefix("L").removeSuffix(";").replace('/', '_').replace('$', '_') + ".smali"
        val target = File(dir, name)
        val r = runCatching {
            withContext(Dispatchers.IO) { target.writeText(st.smaliContent) }
        }
        r.onSuccess {
            AppLogger.i("DexTools", "导出 smali：${target.name}")
            showToast("已导出：${target.name}")
            refresh(true)
        }.onFailure { showToast("导出失败：${it.message}") }
    }
}

/** 从 APK 浏览器菜单直接导出某个 dex 的全部 smali */
fun MainViewModel.exportAllSmaliFor(apkPath: String, dexPath: String) {
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    val dexName = dexPath.substringAfterLast('/')
    val outDir = File(dir, dexName.removeSuffix(".dex") + "_smali")
    if (outDir.exists()) {
        showToast("目录已存在：${outDir.name}")
        return
    }
    viewModelScope.launch {
        _parseProgressState.value = com.ertyu.model.ParseProgressState(
            visible = true, title = "导出 smali", message = dexName
        )
        try {
            val r = DexDecompiler.decompileAll(File(apkPath), dexName, outDir)
            r.onSuccess { count -> showToast("已导出 $count 个 smali 到 ${outDir.name}"); refresh(true) }
                .onFailure { showToast("导出失败：${it.message}") }
        } finally {
            _parseProgressState.value = com.ertyu.model.ParseProgressState()
        }
    }
}

fun MainViewModel.exportAllSmali() {
    val st = ApkToolsState.dexViewerState.value
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    val outDir = File(dir, st.dexName.removeSuffix(".dex") + "_smali")
    if (outDir.exists()) {
        showToast("目录已存在：${outDir.name}（先换个目录或清缓存）")
        return
    }
    viewModelScope.launch {
        _parseProgressState.value = com.ertyu.model.ParseProgressState(
            visible = true, title = "导出 smali", message = st.dexName
        )
        try {
            val r = DexDecompiler.decompileAll(File(st.apkPath), st.dexName, outDir)
            r.onSuccess { count ->
                showToast("已导出 $count 个 smali 到 ${outDir.name}")
                AppLogger.i("DexTools", "导出全部 smali：$count 个")
                refresh(true)
            }.onFailure { showToast("导出失败：${it.message}") }
        } finally {
            _parseProgressState.value = com.ertyu.model.ParseProgressState()
        }
    }
}

fun MainViewModel.clearDexCache() {
    val ctx = getApplication<Application>()
    DexDecompiler.clearCache(ctx.cacheDir)
    showToast("已清空 DEX 反编译缓存")
}

// ---- smali 内搜索 ----
fun MainViewModel.openDexSearch() {
    DexSearchHolder.state.value = com.ertyu.model.DexSearchState(visible = true)
}

fun MainViewModel.closeDexSearch() {
    DexSearchHolder.state.value = com.ertyu.model.DexSearchState()
}

fun MainViewModel.updateDexSearchQuery(q: String) {
    val content = ApkToolsState.dexViewerState.value.smaliContent
    val matches = if (q.isBlank() || content.isBlank()) emptyList() else {
        val out = ArrayList<Int>()
        var idx = content.indexOf(q, 0, ignoreCase = true)
        while (idx >= 0) {
            out.add(idx)
            idx = content.indexOf(q, idx + q.length, ignoreCase = true)
            if (out.size >= 500) break
        }
        out
    }
    DexSearchHolder.state.update { it.copy(query = q, matches = matches, current = 0) }
}

fun MainViewModel.nextDexSearchMatch() {
    DexSearchHolder.state.update { st ->
        if (st.matches.isEmpty()) st else st.copy(current = (st.current + 1) % st.matches.size)
    }
}
