package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.Deobfuscator
import com.ertyu.engine.DexDecompiler
import com.ertyu.engine.SmaliAssembler
import com.ertyu.engine.ApkEditor
import com.ertyu.model.DeobfHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openDeobf() {
    DeobfHolder.state.value = com.ertyu.model.DeobfState(visible = true)
}

fun MainViewModel.closeDeobf() {
    DeobfHolder.state.value = com.ertyu.model.DeobfState()
}

fun MainViewModel.loadMapping(text: String) {
    val mappings = Deobfuscator.parseMapping(text)
    DeobfHolder.state.update {
        it.copy(mappings = mappings, mappingLines = mappings.size,
            message = "解析到 ${mappings.size} 条映射（类 ${mappings.count { m -> m.kind == com.ertyu.engine.MappingEntry.Kind.CLASS }}）")
    }
}

/** 应用 mapping：对 dex 里每个类反编译 smali → 全局替换 → 汇总汇编回 dex → 写回 APK */
fun MainViewModel.applyMappingToApk() {
    val mappings = DeobfHolder.state.value.mappings
    if (mappings.isEmpty()) { showToast("请先导入 mapping.txt"); return }
    val dstate = com.ertyu.ApkToolsState.dexViewerState.value
    val apk = File(dstate.apkPath)
    if (!apk.isFile) { showToast("没有正在编辑的 APK"); return }
    viewModelScope.launch {
        DeobfHolder.state.update { it.copy(busy = true, message = "正在反编译全部类…") }
        val app = getApplication<android.app.Application>()
        val cache = app.cacheDir
        val dexName = dstate.dexName
        val r = DexDecompiler.decompileAll(apk, dexName, File(cache, "deobf/${System.currentTimeMillis()}"))
        if (r.isFailure) {
            DeobfHolder.state.update { it.copy(busy = false, message = "反编译失败：${r.exceptionOrNull()?.message}") }
            showToast("反编译失败：${r.exceptionOrNull()?.message}")
            return@launch
        }
        val smaliDir = File(cache, "deobf/${System.currentTimeMillis() - 1}")
        val smaliFiles = smaliDir.walkTopDown().filter { it.extension == "smali" }.toList()
        var applied = 0
        val edited = ArrayList<String>()
        smaliFiles.forEach { f ->
            val (newText, cnt) = Deobfuscator.applyToSmali(f.readText(), mappings)
            if (cnt > 0) {
                f.writeText(newText)
                applied += cnt
                edited.add(f.absolutePath)
            }
        }
        DeobfHolder.state.update { it.copy(message = "替换 $applied 处，正在汇编 dex…") }
        val dexOut = File(apk.parentFile, ".${dexName}.deobf")
        val ar = SmaliAssembler.assemble(edited, dexOut)
        if (ar.isFailure) {
            DeobfHolder.state.update { it.copy(busy = false, message = "汇编失败：${ar.exceptionOrNull()?.message}") }
            showToast("汇编失败：${ar.exceptionOrNull()?.message}")
            return@launch
        }
        val wr = ApkEditor.rewrite(apk, replace = mapOf(dexName to dexOut))
        dexOut.delete()
        smaliDir.deleteRecursively()
        DeobfHolder.state.update {
            it.copy(busy = false, message = if (wr.isSuccess)
                "反混淆完成：$applied 处替换（需重新签名）"
                else "写回失败：${wr.exceptionOrNull()?.message}")
        }
        if (wr.isSuccess) {
            AppLogger.i("Deobf", "mapping 反混淆完成：$applied 处")
            showToast("反混淆完成，需重新签名才能安装")
            openDexViewerFromApk(apk.absolutePath, dexName)
        } else showToast("写回失败：${wr.exceptionOrNull()?.message}")
    }
}

fun MainViewModel.generateDeobfSuggestions() {
    viewModelScope.launch {
        DeobfHolder.state.update { it.copy(busy = true, message = "正在分析类名…") }
        val st = com.ertyu.model.DexAnalysisHolder.state.value
        val apk = File(com.ertyu.ApkToolsState.dexViewerState.value.apkPath)
        val r = DexDecompiler.listClasses(apk, st.dexName)
        r.onSuccess { names ->
            val details = names.mapNotNull { type ->
                com.ertyu.engine.DexAnalyzer.classDetail(apk, st.dexName, type).getOrNull()
            }
            DeobfHolder.state.update {
                it.copy(busy = false,
                    suggestions = Deobfuscator.heuristicNames(details),
                    junkClasses = Deobfuscator.findJunkClasses(details),
                    message = "建议 ${it.suggestions.size} 个类，发现 ${it.junkClasses.size} 个空壳类")
            }
        }.onFailure {
            DeobfHolder.state.update { it.copy(busy = false, message = "分析失败：${it.message}") }
        }
    }
}

/** 删除垃圾类：从 smali 里移除并汇编回去（简化版：整 dex 反编译→删文件→汇编） */
fun MainViewModel.removeJunkClasses() {
    val junk = DeobfHolder.state.value.junkClasses.toSet()
    if (junk.isEmpty()) { showToast("没有可清理的空壳类"); return }
    val dstate = com.ertyu.ApkToolsState.dexViewerState.value
    val apk = File(dstate.apkPath)
    viewModelScope.launch {
        DeobfHolder.state.update { it.copy(busy = true, message = "正在清理空壳类…") }
        val cache = getApplication<android.app.Application>().cacheDir
        val dir = File(cache, "junk_${System.currentTimeMillis()}")
        val r = DexDecompiler.decompileAll(apk, dstate.dexName, dir)
        if (r.isFailure) {
            DeobfHolder.state.update { it.copy(busy = false, message = "反编译失败：${r.exceptionOrNull()?.message}") }
            return@launch
        }
        var removed = 0
        dir.walkTopDown().filter { it.extension == "smali" }.forEach { f ->
            val type = "L" + f.absolutePath.substringAfter(dir.absolutePath).trimStart('/')
                .removeSuffix(".smali").replace('/', '.') + ";"
            // 同时匹配 / 与 . 两种写法
            if (type in junk || type.replace('.', '/') in junk) {
                if (f.delete()) removed++
            }
        }
        val dexOut = File(apk.parentFile, ".${dstate.dexName}.junk")
        val ar = SmaliAssembler.assemble(dir.walkTopDown().filter { it.extension == "smali" }.map { it.absolutePath }.toList(), dexOut)
        if (ar.isSuccess) {
            val wr = ApkEditor.rewrite(apk, replace = mapOf(dstate.dexName to dexOut))
            if (wr.isSuccess) {
                showToast("已删除 $removed 个空壳类（需重新签名）")
                DeobfHolder.state.update { it.copy(busy = false, junkClasses = emptyList(), message = "已删除 $removed 个空壳类") }
                openDexViewerFromApk(apk.absolutePath, dstate.dexName)
            } else DeobfHolder.state.update { it.copy(busy = false, message = "写回失败：${wr.exceptionOrNull()?.message}") }
        } else DeobfHolder.state.update { it.copy(busy = false, message = "汇编失败：${ar.exceptionOrNull()?.message}") }
        dexOut.delete(); dir.deleteRecursively()
    }
}
