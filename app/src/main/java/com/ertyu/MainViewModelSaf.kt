package com.ertyu

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope

/** 通用 SAF 目录授权请求：targetIsLeft 决定授权后打开哪个面板 */
data class SafRequest(val active: Boolean = false, val targetIsLeft: Boolean = true)

val _safRequestState = MutableStateFlow(SafRequest())

/** 兼容旧的 Termux Home 入口：Termux 运行时其 DocumentsProvider 才注册，先拉起再访问 */
fun MainViewModel.openTermuxHome(isLeft: Boolean) {
    val context = getApplication<Application>()
    val pm = context.packageManager
    val launchIntent = pm.getLaunchIntentForPackage("com.termux")
    if (launchIntent == null) {
        _toast.value = "未检测到包名为 com.termux 的应用（UTermux）"
        return
    }
    val saved = com.ertyu.engine.SafRootStore.loadTermux(context)
    viewModelScope.launch {
        // 若 provider 尚未注册，先启动 Termux 并等待其 DocumentsProvider 上线
        if (com.ertyu.engine.SafRootStore.providerAvailable(context, Uri.parse("content://com.termux.documents/tree/home"))) {
            // 已可用
        } else {
            runCatching { context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            var ready = false
            repeat(20) {
                if (com.ertyu.engine.SafRootStore.providerAvailable(context, Uri.parse("content://com.termux.documents/tree/home"))) {
                    ready = true
                    return@repeat
                }
                delay(300L)
            }
            if (!ready && saved == null) {
                _toast.value = "Termux 已启动，请在弹出的选择器中授权其 home 目录"
            }
        }
        if (saved != null) {
            openDirectory(isLeft, saved)
        } else {
            _safRequestState.value = SafRequest(active = true, targetIsLeft = isLeft)
        }
    }
}

/** 通用：请求添加任意 SAF 授权目录 */
fun MainViewModel.requestSafDirectory(isLeft: Boolean) {
    _safRequestState.value = SafRequest(active = true, targetIsLeft = isLeft)
}

/** SAF 授权成功：命名并保存，打开目标面板 */
fun MainViewModel.onSafGranted(uri: Uri, targetIsLeft: Boolean, suggestedName: String? = null) {
    val context = getApplication<Application>()
    // 从 URI 推断一个可读名称
    val name = suggestedName ?: runCatching {
        val docId = if (uri.pathSegments.firstOrNull() == "tree")
            android.provider.DocumentsContract.getTreeDocumentId(uri)
        else android.provider.DocumentsContract.getDocumentId(uri)
        docId.substringAfterLast(':').substringAfterLast('/').ifBlank { docId }
    }.getOrDefault("授权目录")
    com.ertyu.engine.SafRootStore.add(context, name, uri)
    com.ertyu.model.SafManagerHolder.visible.value = false
    openDirectory(targetIsLeft, uri)
    _toast.value = "已授权：$name"
}

/** 兼容旧调用名（AppRoot 里已改，保留给可能的外部引用） */
fun MainViewModel.onTermuxSafGranted(uri: Uri) = onSafGranted(uri, true, "Termux Home")

fun MainViewModel.dismissTermuxSafRequest() {
    _safRequestState.value = _safRequestState.value.copy(active = false)
}
