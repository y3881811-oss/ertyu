package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ChecksumManifest
import com.ertyu.engine.DeepDirCompare
import com.ertyu.engine.ExtensionStats
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.DeepCompareHolder
import com.ertyu.model.ExtStatsHolder
import com.ertyu.model.FileItem
import com.ertyu.model.ManifestVerifyHolder
import com.ertyu.model.ManifestVerifyState
import com.ertyu.model.DeepCompareState
import com.ertyu.model.ExtStatsState
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

// ---- 校验清单 ----
fun MainViewModel.openManifestVerify() {
    ManifestVerifyHolder.state.value = ManifestVerifyState(visible = true)
}

fun MainViewModel.closeManifestVerify() {
    ManifestVerifyHolder.state.value = ManifestVerifyState()
}

fun MainViewModel.parseManifest(text: String) {
    val entries = ChecksumManifest.parse(text)
    ManifestVerifyHolder.state.update {
        it.copy(
            text = text,
            entries = entries,
            message = if (entries.isEmpty() && text.isNotBlank()) "没解析出条目（每行格式：哈希␠␠路径）"
                      else "解析到 ${entries.size} 条"
        )
    }
}

fun MainViewModel.runManifestVerify() {
    val st = ManifestVerifyHolder.state.value
    if (st.entries.isEmpty()) {
        showToast("请先粘贴清单内容")
        return
    }
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        ManifestVerifyHolder.state.update { it.copy(busy = true) }
        val problems = ChecksumManifest.verify(dir, st.entries)
        ManifestVerifyHolder.state.update {
            it.copy(
                busy = false,
                results = problems,
                message = if (problems.isEmpty()) "全部 ${st.entries.size} 个文件校验通过 ✓"
                          else "发现 ${problems.size} 个问题（缺失/改动）"
            )
        }
    }
}

// ---- 深度对比 ----
fun MainViewModel.openDeepCompare() {
    val left = leftPanel.value.currentUri?.path?.let(::File)
    val right = rightPanel.value.currentUri?.path?.let(::File)
    if (left == null || right == null) {
        showToast("左右面板目录都要可用")
        return
    }
    DeepCompareHolder.state.value = DeepCompareState(visible = true)
    viewModelScope.launch {
        val diffs = DeepDirCompare.compare(left, right) { done, total ->
            DeepCompareHolder.state.update { it.copy(progress = "对比 $done/$total") }
        }
        DeepCompareHolder.state.update { it.copy(diffs = diffs, progress = "", busy = false) }
        showToast("对比完成：发现 ${diffs.size} 处差异")
    }
}

fun MainViewModel.closeDeepCompare() {
    DeepCompareHolder.state.value = DeepCompareState()
}

// ---- 扩展名统计 ----
fun MainViewModel.openExtStats() {
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    ExtStatsHolder.state.value = ExtStatsState(visible = true, title = dir.name)
    viewModelScope.launch {
        val stats = ExtensionStats.collect(dir)
        ExtStatsHolder.state.update {
            it.copy(
                stats = stats,
                totalCount = stats.sumOf { s -> s.count },
                totalSize = stats.sumOf { s -> s.size }
            )
        }
    }
}

fun MainViewModel.closeExtStats() {
    ExtStatsHolder.state.value = ExtStatsState()
}
