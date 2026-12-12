package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ApkEditor
import com.ertyu.engine.SmaliAssembler
import com.ertyu.model.ApkToolsState
import com.ertyu.model.DexMapHolder
import com.ertyu.model.SmaliEditHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openSmaliEditor(className: String, smali: String) {
    SmaliEditHolder.state.value = com.ertyu.model.SmaliEditState(
        visible = true, className = className, original = smali, current = smali
    )
}

fun MainViewModel.closeSmaliEditor() {
    SmaliEditHolder.state.value = com.ertyu.model.SmaliEditState()
}

fun MainViewModel.updateSmaliText(text: String) {
    SmaliEditHolder.state.update { it.copy(current = text) }
}

/** 保存：汇编 smali → 替换 APK 里的 classes.dex → 提示重签名 */
fun MainViewModel.saveSmaliToApk() {
    val st = SmaliEditHolder.state.value
    if (!st.visible || st.busy) return
    val dexState = ApkToolsState.dexViewerState.value
    if (dexState.apkPath.isBlank() || dexState.dexName.isBlank()) {
        showToast("没有正在编辑的 DEX")
        return
    }
    viewModelScope.launch {
        SmaliEditHolder.state.update { it.copy(busy = true, message = "正在汇编 dex…") }
        val apk = File(dexState.apkPath)
        val dexFile = File(apk.parentFile, ".${dexState.dexName}.new")
        val r = SmaliAssembler.assemble(st.current, dexFile)
        if (r.isFailure) {
            SmaliEditHolder.state.update {
                it.copy(busy = false, message = "汇编失败：${r.exceptionOrNull()?.message}")
            }
            showToast("汇编失败：${r.exceptionOrNull()?.message}")
            return@launch
        }
        SmaliEditHolder.state.update { it.copy(message = "正在写回 APK…") }
        val rr = ApkEditor.rewrite(apk, replace = mapOf(dexState.dexName to dexFile))
        dexFile.delete()
        rr.onSuccess {
            SmaliEditHolder.state.value = com.ertyu.model.SmaliEditState()
            AppLogger.i("DexEdit", "smali 已写回 ${dexState.dexName}")
            showToast("已保存，需重新签名才能安装")
            // 重新打开 dex 查看器刷新
            dexState.let { s ->
                openDexViewerFromApk(s.apkPath, s.dexName)
            }
        }.onFailure {
            SmaliEditHolder.state.update { it.copy(busy = false, message = "写回失败：${it.message}") }
            showToast("写回失败：${it.message}")
        }
    }
}

// ===== DEX 分析页的字符串搜索/XREF 结果里，点击查看/编辑 =====
fun MainViewModel.openSmaliFromAnalysis(className: String) {
    val st = com.ertyu.model.DexAnalysisHolder.state.value
    viewModelScope.launch {
        val r = com.ertyu.engine.DexAnalyzer.classDetail(
            File(ApkToolsState.dexViewerState.value.apkPath), st.dexName, className
        )
        r.onSuccess {
            // 直接反编译这个类拿到 smali
            val app = getApplication<android.app.Application>()
            val rr = com.ertyu.engine.DexDecompiler.decompileClass(
                java.io.File(ApkToolsState.dexViewerState.value.apkPath),
                st.dexName, className, app.cacheDir
            )
            rr.onSuccess { smali -> openSmaliEditor(className, smali) }
                .onFailure { showToast("反编译失败：${it.message}") }
        }.onFailure { showToast(it.message ?: "找不到类") }
    }
}
