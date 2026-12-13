package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.FtpClientEngine
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.RemoteEntry
import com.ertyu.engine.TaskCenter
import com.ertyu.model.FtpHolder
import com.ertyu.model.FtpState
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * FTP 客户端 ViewModel 扩展（独立新文件），仿 MainViewModelSftp。
 */
fun MainViewModel.openFtp() {
    FtpHolder.state.value = FtpState(
        visible = true,
        host = FtpHolder.state.value.host,
        port = FtpHolder.state.value.port,
        user = FtpHolder.state.value.user
    )
}

fun MainViewModel.closeFtp() {
    FtpClientEngine.disconnect()
    FtpHolder.state.value = FtpState()
}

fun MainViewModel.ftpConnect(host: String, port: Int, user: String, password: String) {
    val snap = FtpHolder.state.value
    if (snap.connecting) return
    if (host.isBlank()) { showToast("请填写主机地址"); return }
    FtpHolder.state.update {
        it.copy(connecting = true, connected = false, error = null, host = host, port = port, user = user)
    }
    viewModelScope.launch {
        FtpClientEngine.connect(host, port, user, password).onSuccess {
            FtpHolder.state.update { it.copy(connecting = false, connected = true) }
            AppLogger.i("Ftp", "已连接 $user@$host:$port")
            ftpOpen("/")
        }.onFailure { e ->
            AppLogger.e("Ftp", "连接失败 $user@$host:$port", e)
            FtpHolder.state.update {
                it.copy(connecting = false, error = e.message ?: "连接失败，请检查地址/账号/密码")
            }
        }
    }
}

fun MainViewModel.ftpOpen(path: String) {
    FtpHolder.state.update { it.copy(loading = true, error = null) }
    viewModelScope.launch {
        FtpClientEngine.list(path).onSuccess { list ->
            FtpHolder.state.update { it.copy(loading = false, path = path, entries = list) }
        }.onFailure { e ->
            FtpHolder.state.update { it.copy(loading = false, error = e.message ?: "读取目录失败") }
        }
    }
}

fun MainViewModel.ftpGoUp() {
    val path = FtpHolder.state.value.path
    if (path == "/" || path.isBlank()) return
    val parent = path.trimEnd('/').substringBeforeLast('/', "")
    ftpOpen(if (parent.isEmpty()) "/" else parent)
}

fun MainViewModel.ftpRefresh() {
    ftpOpen(FtpHolder.state.value.path)
}

/** 下载远端文件到左侧当前目录（重名自动改名，绝不覆盖） */
fun MainViewModel.ftpDownload(entry: RemoteEntry) {
    val localDir = leftPanel.value.currentUri?.path?.let(::File)
    if (localDir == null) { showToast("左面板没有打开目录"); return }
    val existing = localDir.list()?.toSet() ?: emptySet()
    val finalName = generateUniqueFileName(entry.name, existing)
    val target = File(localDir, finalName)
    FtpHolder.state.update { it.copy(busyText = "正在下载 ${entry.name}") }
    val taskId = TaskCenter.start("下载 ${entry.name}", "FTP", null, retry = { ftpDownload(entry) })
    viewModelScope.launch {
        FtpClientEngine.download(entry.path, target) { done ->
            val total = entry.size.coerceAtLeast(1)
            FtpHolder.state.update {
                it.copy(busyText = "正在下载 ${entry.name}（${ItemSizeEngine.format(done)}/${ItemSizeEngine.format(total)}）")
            }
        }.onSuccess {
            TaskCenter.finish(taskId, true, "已下载 ${entry.name}")
            FtpHolder.state.update { it.copy(busyText = "") }
            showToast(if (finalName == entry.name) "已下载 ${entry.name}" else "已下载为 $finalName（同名已存在）")
            invalidateSizeFor(localDir.absolutePath)
            refresh(true)
        }.onFailure { e ->
            TaskCenter.finish(taskId, false, e.message ?: "下载失败")
            AppLogger.e("Ftp", "下载失败 ${entry.path}", e)
            FtpHolder.state.update { it.copy(busyText = "", error = e.message ?: "下载失败") }
        }
    }
}

/** 上传左面板选中的文件上传到当前远端目录 */
fun MainViewModel.ftpUploadSelected() {
    val snap = FtpHolder.state.value
    val panel = leftPanel.value
    val items = panel.items.filter { panel.selectedUris.contains(it.uriString) && !it.isDirectory }
    if (items.isEmpty()) { showToast("请先在左面板选中要上传的文件"); return }
    val remoteDir = snap.path
    val taskId = TaskCenter.start("上传 ${items.size} 个文件", "FTP", null, retry = { ftpUploadSelected() })
    viewModelScope.launch {
        var ok = 0
        var fail = 0
        var renamed = 0
        val used = snap.entries.map { it.name }.toMutableSet()
        for (item in items) {
            val local = File(item.path)
            if (!local.isFile) { fail++; continue }
            val name = generateUniqueFileName(item.name, used)
            if (name != item.name) renamed++
            used.add(name)
            FtpHolder.state.update { it.copy(busyText = "正在上传 ${item.name}") }
            val r = FtpClientEngine.upload(local, remoteDir, name) { done ->
                FtpHolder.state.update {
                    it.copy(busyText = "正在上传 ${item.name}（${ItemSizeEngine.format(done)}）")
                }
            }
            if (r.isSuccess) ok++ else {
                fail++
                AppLogger.e("Ftp", "上传失败 ${item.path} -> $remoteDir/$name", r.exceptionOrNull())
            }
        }
        TaskCenter.finish(taskId, ok > 0, "成功 $ok 项${if (fail > 0) "，失败 $fail 项" else ""}")
        FtpHolder.state.update { it.copy(busyText = "") }
        showToast("上传完成：成功 $ok 项${if (fail > 0) "，失败 $fail 项" else ""}${if (renamed > 0) "，$renamed 项因重名改名" else ""}")
        ftpRefresh()
    }
}
