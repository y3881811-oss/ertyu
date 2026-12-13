package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.model.MultiTargetCopyHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * 批量复制到多个目标目录（独立新文件，见 model/MultiTargetCopyState.kt）。
 * 每个源 × 每个目标各复制一次；目标里已存在同名项则跳过（不覆盖，避免数据丢失）。
 */
fun MainViewModel.openMultiTargetCopy(sources: List<String>) {
    if (sources.isEmpty()) { showToast("请先选择文件"); return }
    MultiTargetCopyHolder.state.value = com.ertyu.model.MultiTargetCopyState(
        visible = true, sources = sources
    )
}

fun MainViewModel.closeMultiTargetCopy() {
    MultiTargetCopyHolder.state.value = com.ertyu.model.MultiTargetCopyState()
}

fun MainViewModel.confirmMultiTargetCopy(targetText: String) {
    val snap = MultiTargetCopyHolder.state.value
    if (!snap.visible || snap.busy) return
    val targets = targetText.lineSequence()
        .map { it.trim().trimEnd('/') }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
    if (targets.isEmpty()) {
        MultiTargetCopyHolder.state.update { it.copy(error = "请至少填写一个目标目录（每行一个）") }
        return
    }
    // 校验所有目标都是已存在的目录
    val invalid = targets.firstOrNull { !File(it).isDirectory }
    if (invalid != null) {
        MultiTargetCopyHolder.state.update { it.copy(error = "不是有效目录：$invalid") }
        return
    }
    val sources = snap.sources
    closeMultiTargetCopy()
    viewModelScope.launch {
        var ok = 0
        var skipped = 0
        var fail = 0
        for (targetPath in targets) {
            val targetDir = File(targetPath)
            val existing = (targetDir.listFiles()?.map { it.name } ?: emptyList()).toMutableSet()
            for (uriString in sources) {
                try {
                    val src = android.net.Uri.parse(uriString).path?.let(::File)
                    if (src == null || !src.exists()) { fail++; continue }
                    val name = generateUniqueFileName(src.name, existing)
                    if (name != src.name) { skipped++; continue } // 同名不覆盖，跳过
                    val done = engine.copy(
                        android.net.Uri.fromFile(src),
                        android.net.Uri.fromFile(targetDir)
                    ) { }
                    if (done) { ok++; existing.add(src.name) } else fail++
                } catch (_: Exception) {
                    fail++
                }
            }
        }
        showToast("批量复制完成：成功 $ok，跳过(同名) $skipped，失败 $fail")
        AppLogger.i("MultiCopy", "源 ${sources.size} × 目标 ${targets.size}：成功 $ok 跳过 $skipped 失败 $fail")
        refresh(true); refresh(false)
    }
}
