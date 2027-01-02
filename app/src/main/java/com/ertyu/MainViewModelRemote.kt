package com.ertyu

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.RemoteEndpoint
import com.ertyu.engine.RemoteEndpointStore
import com.ertyu.engine.RemoteFileEngine
import com.ertyu.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 打开「网络位置」管理页 */
fun MainViewModel.openRemoteManager() {
    com.ertyu.model.RemoteManagerHolder.visible.value = true
}

fun MainViewModel.closeRemoteManager() {
    com.ertyu.model.RemoteManagerHolder.visible.value = false
}

/** 保存网络位置配置（密码/密钥口令只存内存） */
fun MainViewModel.saveRemoteEndpoint(ep: RemoteEndpoint, password: String, keyPassphrase: String = "") {
    RemoteEndpointStore.add(ep)
    if (password.isNotEmpty() || keyPassphrase.isNotEmpty()) {
        RemoteEndpointStore.setSecret(ep.id, password, keyPassphrase)
    }
    showToast("已保存网络位置：${ep.name}")
}

fun MainViewModel.removeRemoteEndpoint(id: String) {
    RemoteEndpointStore.remove(id)
    showToast("已移除网络位置")
}

/**
 * 输入密码后连接并在主面板打开该网络位置。
 * 先验证能连上（避免打开后一片空白）。
 */
fun MainViewModel.connectRemoteEndpoint(
    ep: RemoteEndpoint,
    password: String,
    keyPassphrase: String = "",
    isLeft: Boolean = true
) {
    val app = getApplication<Application>()
    RemoteEndpointStore.setSecret(ep.id, password, keyPassphrase)
    viewModelScope.launch {
        showToast("正在连接 ${ep.name} …")
        val ok = withContext(Dispatchers.IO) {
            try {
                RemoteFileEngine(app).testEndpoint(ep)
            } catch (_: Exception) {
                false
            }
        }
        if (!ok) {
            RemoteEndpointStore.dropSftpSession(ep.id)
            showToast("连接失败：请检查地址、账号或密码")
            return@launch
        }
        com.ertyu.model.RemoteManagerHolder.visible.value = false
        openDirectory(isLeft, RemoteFileEngine.uriOf(ep.id, "/"))
    }
}

/** 生成新网络位置的默认 id + 名称 */
fun newRemoteEndpointId(): String = RemoteEndpointStore.newId()

/**
 * 主面板里点击远程文件：先下载到缓存再用本地方式打开。
 * 目录由调用方直接通过 openDirectory 处理。
 */
fun MainViewModel.openRemoteItem(item: FileItem) {
    if (item.isDirectory) return
    if (com.ertyu.model.ArchiveFormat.isArchive(item.name)) {
        showToast("网络上的压缩包请先复制到本地目录再解压")
        return
    }
    viewModelScope.launch {
        showToast("正在下载 ${item.name}…")
        val cached = withContext(Dispatchers.IO) {
            val dir = File(getApplication<Application>().cacheDir, "remote_open").apply { mkdirs() }
            val target = File(dir, item.name)
            val ok = try {
                engine.copy(item.uri, Uri.fromFile(dir))
            } catch (_: Exception) {
                false
            }
            if (ok && target.isFile) target else null
        }
        if (cached == null) {
            showToast("下载失败：${item.name}")
            return@launch
        }
        val localItem = item.copy(
            uri = Uri.fromFile(cached),
            uriString = Uri.fromFile(cached).toString(),
            path = cached.absolutePath,
            size = cached.length()
        )
        openFile(localItem)
    }
}
