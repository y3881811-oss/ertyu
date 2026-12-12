package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ChecksumManifest
import com.ertyu.engine.LinkInfoEngine
import com.ertyu.engine.ManifestDiffEngine
import com.ertyu.engine.StorageBenchmark
import com.ertyu.model.BenchmarkHolder
import com.ertyu.model.FileItem
import com.ertyu.model.LinkInfoHolder
import com.ertyu.model.ManifestDiffHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openBenchmark() {
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用"); return
    }
    BenchmarkHolder.state.value = com.ertyu.model.BenchmarkState(visible = true, running = true)
    viewModelScope.launch {
        val r = StorageBenchmark.run(dir)
        r.onSuccess { res -> BenchmarkHolder.state.update { it.copy(running = false, result = res) } }
            .onFailure { e -> BenchmarkHolder.state.update { it.copy(running = false, error = e.message) } }
    }
}

fun MainViewModel.closeBenchmark() {
    BenchmarkHolder.state.value = com.ertyu.model.BenchmarkState()
}

fun MainViewModel.showLinkInfo(item: FileItem) {
    LinkInfoHolder.state.value = com.ertyu.model.LinkInfoState(visible = true)
    viewModelScope.launch {
        val r = LinkInfoEngine.of(File(item.path))
        r.onSuccess { info -> LinkInfoHolder.state.update { it.copy(info = info) } }
            .onFailure { e -> LinkInfoHolder.state.update { it.copy(error = e.message) } }
    }
}

fun MainViewModel.closeLinkInfo() {
    LinkInfoHolder.state.value = com.ertyu.model.LinkInfoState()
}

fun MainViewModel.openManifestDiff() {
    ManifestDiffHolder.state.value = com.ertyu.model.ManifestDiffState(visible = true)
}

fun MainViewModel.closeManifestDiff() {
    ManifestDiffHolder.state.value = com.ertyu.model.ManifestDiffState()
}

fun MainViewModel.runManifestDiff(textA: String, textB: String) {
    val a = ChecksumManifest.parse(textA)
    val b = ChecksumManifest.parse(textB)
    if (a.isEmpty() || b.isEmpty()) {
        ManifestDiffHolder.state.update {
            it.copy(textA = textA, textB = textB, message = "两份清单都要有条目（每行：哈希␠␠路径）")
        }
        return
    }
    val diff = ManifestDiffEngine.compare(a, b)
    ManifestDiffHolder.state.update {
        it.copy(textA = textA, textB = textB, diff = diff,
            message = "仅A ${diff.onlyInA.size} · 仅B ${diff.onlyInB.size} · 内容不同 ${diff.different.size} · 相同 ${diff.same}")
    }
}
