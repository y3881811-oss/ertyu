package com.ertyu

import android.app.Application
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow

// 用于通知 UI 层拉起 SAF 选择器的状态
val _termuxSafRequestState = MutableStateFlow(false)

fun MainViewModel.openTermuxHome(isLeft: Boolean) {
    val context = getApplication<Application>()
    val pm = context.packageManager

    // 确认包名是否存在（UTermux / Termux）
    try {
        pm.getPackageInfo("com.termux", 0)
    } catch (e: PackageManager.NameNotFoundException) {
        _toast.value = "未检测到包名为 com.termux 的应用（UTermux）"
        return
    }

    // 已有持久化授权的树 URI：直接打开，无需重复选择
    val saved = com.ertyu.engine.SafRootStore.loadTermux(context)
    if (saved != null) {
        openDirectory(isLeft, saved)
        return
    }

    // 首次使用：请求 UI 层拉起 SAF 目录选择器
    _termuxSafRequestState.value = true
}

/** SAF 授权成功后调用：持久化权限并打开目录 */
fun MainViewModel.onTermuxSafGranted(uri: android.net.Uri) {
    val context = getApplication<Application>()
    com.ertyu.engine.SafRootStore.saveTermux(context, uri)
    openDirectory(true, uri)
    _toast.value = "已授权 Termux Home，下次可直接访问"
}

fun MainViewModel.dismissTermuxSafRequest() {
    _termuxSafRequestState.value = false
}
