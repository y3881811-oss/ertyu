package com.ertyu

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow

/** 通用 SAF 目录授权请求：targetIsLeft 决定授权后打开哪个面板 */
data class SafRequest(val active: Boolean = false, val targetIsLeft: Boolean = true)

val _safRequestState = MutableStateFlow(SafRequest())

/** 兼容旧的 Termux Home 入口：已授权直接打开，否则弹 SAF */
fun MainViewModel.openTermuxHome(isLeft: Boolean) {
    val context = getApplication<Application>()
    try {
        context.packageManager.getPackageInfo("com.termux", 0)
    } catch (e: PackageManager.NameNotFoundException) {
        _toast.value = "未检测到包名为 com.termux 的应用（UTermux）"
        return
    }
    val saved = com.ertyu.engine.SafRootStore.loadTermux(context)
    if (saved != null && com.ertyu.engine.SafRootStore.providerAvailable(context, saved)) {
        openDirectory(isLeft, saved)
        return
    }
    if (saved != null) {
        // 旧授权的 provider 已失效（如 Termux 更新/卸载），清除后重新授权
        com.ertyu.engine.SafRootStore.remove(context, saved)
        _toast.value = "Termux 授权已失效，请重新选择目录"
    }
    _safRequestState.value = SafRequest(active = true, targetIsLeft = isLeft)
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
