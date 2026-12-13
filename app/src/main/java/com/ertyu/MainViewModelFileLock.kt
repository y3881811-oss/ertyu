package com.ertyu

import android.app.Application
import com.ertyu.engine.AppLogger
import com.ertyu.engine.FileLockStore
import com.ertyu.model.FileLockHolder
import kotlinx.coroutines.flow.update

/**
 * 文件/文件夹锁（独立新文件）：打开拦截 + 设置/解锁。
 */
fun MainViewModel.isFileLocked(path: String): Boolean {
    if (path.isBlank()) return false
    return FileLockStore.isLocked(getApplication(), path)
}

/** 打开被锁项时请求密码；onVerified 在校验成功后调用 */
fun MainViewModel.requestFileUnlock(path: String, onVerified: () -> Unit) {
    FileLockHolder.pendingAction = onVerified
    FileLockHolder.state.value = com.ertyu.model.FileLockState(
        visible = true, mode = "verify", paths = listOf(path)
    )
}

/** 批量设置密码（选中项） */
fun MainViewModel.requestSetFileLock(paths: List<String>) {
    if (paths.isEmpty()) { showToast("请先选择文件"); return }
    FileLockHolder.state.value = com.ertyu.model.FileLockState(
        visible = true, mode = "set", paths = paths
    )
}

/** 批量解除密码（选中项） */
fun MainViewModel.requestRemoveFileLock(paths: List<String>) {
    if (paths.isEmpty()) { showToast("请先选择文件"); return }
    FileLockHolder.state.value = com.ertyu.model.FileLockState(
        visible = true, mode = "remove", paths = paths
    )
}

fun MainViewModel.closeFileLockDialog() {
    FileLockHolder.pendingAction = null
    FileLockHolder.state.value = com.ertyu.model.FileLockState()
}

/** 对话框提交：mode=verify 校验后放行；set 设置；remove 解除 */
fun MainViewModel.submitFileLock(pin: String) {
    val st = FileLockHolder.state.value
    if (!st.visible || st.busy) return
    val ctx = getApplication<Application>()
    when (st.mode) {
        "verify" -> {
            val path = st.paths.firstOrNull().orEmpty()
            if (!FileLockStore.verify(ctx, path, pin)) {
                FileLockHolder.state.update { it.copy(error = "密码错误") }
                return
            }
            val action = FileLockHolder.pendingAction
            closeFileLockDialog()
            action?.invoke()
        }
        "set" -> {
            if (pin.length < 4) {
                FileLockHolder.state.update { it.copy(error = "密码至少 4 位") }
                return
            }
            var ok = 0
            st.paths.forEach { if (FileLockStore.setLock(ctx, it, pin)) ok++ }
            closeFileLockDialog()
            showToast("已锁定 $ok 项，请记住密码")
            AppLogger.i("FileLock", "设置锁定 $ok 项")
        }
        "remove" -> {
            // 解除需要校验其中任一项的密码，防止他人随意解锁
            val path = st.paths.firstOrNull().orEmpty()
            if (!FileLockStore.verify(ctx, path, pin)) {
                FileLockHolder.state.update { it.copy(error = "密码错误") }
                return
            }
            st.paths.forEach { FileLockStore.removeLock(ctx, it) }
            closeFileLockDialog()
            showToast("已解除 ${st.paths.size} 项的锁定")
            AppLogger.i("FileLock", "解除锁定 ${st.paths.size} 项")
        }
    }
}
