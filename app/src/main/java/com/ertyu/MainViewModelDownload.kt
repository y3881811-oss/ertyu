package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.DownloadEngine
import com.ertyu.model.DownloadHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.updateDownloadUrl(url: String) {
    DownloadHolder.state.update {
        it.copy(url = url, fileName = if (it.fileName.isBlank()) DownloadEngine.guessName(url) else it.fileName)
    }
}

fun MainViewModel.updateDownloadName(name: String) {
    DownloadHolder.state.update { it.copy(fileName = name) }
}

fun MainViewModel.updateDownloadThreads(threads: Int) {
    DownloadHolder.state.update { it.copy(threads = threads.coerceIn(1, 512)) }
}

fun MainViewModel.startUrlDownload() {
    val st = DownloadHolder.state.value
    if (st.url.isBlank() || !st.url.startsWith("http", ignoreCase = true)) {
        showToast("请输入以 http(s) 开头的链接")
        return
    }
    if (st.downloading) return
    val dir = leftPanel.value.currentUri?.path?.let(::File)
    if (dir == null) {
        showToast("左面板目录不可用")
        return
    }
    val name = st.fileName.ifBlank { DownloadEngine.guessName(st.url) }
    val dest = File(dir, name)
    if (dest.exists()) {
        showToast("同名文件已存在：${name}")
        return
    }
    viewModelScope.launch {
        DownloadHolder.state.update { it.copy(downloading = true, done = 0, total = 0, detectedThreads = 0, message = "") }
        val r = DownloadEngine.download(st.url, dest, { done, total ->
            DownloadHolder.state.update { it.copy(done = done, total = total) }
        }, threads = st.threads, onThreadsResolved = { n ->
            DownloadHolder.state.update { it.copy(detectedThreads = n) }
        })
        DownloadHolder.state.update { it.copy(downloading = false) }
        r.onSuccess {
            AppLogger.i("Download", "下载完成 ${it.name}")
            DownloadHolder.state.value = com.ertyu.model.DownloadState(message = "已下载：${it.name}")
            showToast("已下载：${it.name}")
            refresh(true)
        }.onFailure {
            val partial = if (dest.exists()) "（已保留未完成的文件，可手动续传）" else ""
            DownloadHolder.state.update { s -> s.copy(message = "失败：${it.message} $partial") }
            showToast("下载失败：${it.message}")
        }
    }
}

fun MainViewModel.openUrlDownload() {
    DownloadHolder.state.update { it.copy(visible = true) }
}

fun MainViewModel.closeUrlDownload() {
    DownloadHolder.state.value = com.ertyu.model.DownloadState()
}
