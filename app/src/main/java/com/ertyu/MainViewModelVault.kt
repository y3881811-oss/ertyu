package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.VaultEngine
import com.ertyu.engine.VaultEntry
import com.ertyu.model.FileItem
import com.ertyu.model.VaultHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun MainViewModel.openVault() {
    VaultHolder.password = ""
    VaultHolder.state.value = com.ertyu.model.VaultState(
        visible = true,
        hasPassword = VaultEngine.hasPassword()
    )
}

fun MainViewModel.closeVault() {
    VaultHolder.password = ""
    VaultHolder.state.value = com.ertyu.model.VaultState()
}

fun MainViewModel.createVault(password: String, confirm: String): Boolean {
    if (password.length < 4) {
        showToast("密码至少 4 位")
        return false
    }
    if (password != confirm) {
        showToast("两次输入的密码不一致")
        return false
    }
    val ok = VaultEngine.setPassword(password)
    if (!ok) {
        showToast("创建失败")
        return false
    }
    VaultHolder.password = password
    VaultHolder.state.update { it.copy(hasPassword = true, unlocked = true, entries = emptyList()) }
    AppLogger.i("Vault", "隐私空间已创建")
    showToast("隐私空间已创建，请牢记密码（忘记无法恢复）")
    val pending = VaultHolder.pendingItems
    VaultHolder.pendingItems = emptyList()
    if (pending.isNotEmpty()) importToVault(pending)
    return true
}

/** 从文件列表发起：已解锁直接移入，否则先跳到解锁页 */
fun MainViewModel.requestImportToVault(items: List<FileItem>) {
    if (items.isEmpty()) return
    if (VaultHolder.password.isNotBlank()) {
        importToVault(items)
        return
    }
    VaultHolder.pendingItems = items
    openVault()
    showToast("请先解锁/创建隐私空间，解锁后会自动移入")
}

fun MainViewModel.unlockVault(password: String) {
    if (!VaultEngine.verify(password)) {
        VaultHolder.state.update { it.copy(error = "密码错误") }
        return
    }
    VaultHolder.password = password
    VaultHolder.state.update {
        it.copy(unlocked = true, error = null, entries = VaultEngine.list())
    }
    AppLogger.i("Vault", "隐私空间已解锁")
    val pending = VaultHolder.pendingItems
    VaultHolder.pendingItems = emptyList()
    if (pending.isNotEmpty()) importToVault(pending)
    com.ertyu.model.VaultHolder.pendingImportFromText?.let { (name, content) ->
        com.ertyu.model.VaultHolder.pendingImportFromText = null
        doSaveEditorToVault(content, name)
    }
}

fun MainViewModel.lockVault() {
    VaultHolder.password = ""
    VaultHolder.state.update { it.copy(unlocked = false, entries = emptyList()) }
}

fun MainViewModel.refreshVault() {
    VaultHolder.state.update { it.copy(entries = VaultEngine.list()) }
}

/** 把选中的文件/文件夹移入隐私空间 */
fun MainViewModel.importToVault(items: List<FileItem>) {
    val pwd = VaultHolder.password
    if (pwd.isBlank()) {
        showToast("请先解锁隐私空间")
        return
    }
    if (items.isEmpty()) return
    viewModelScope.launch {
        VaultHolder.state.update { it.copy(busy = true, busyText = "正在加密 0/${items.size}") }
        var ok = 0
        var fail = 0
        for ((index, item) in items.withIndex()) {
            val file = item.uri.path?.let(::File)
            if (file == null || !file.exists()) {
                fail++
                continue
            }
            VaultHolder.state.update { it.copy(busyText = "正在加密 ${index + 1}/${items.size}：${item.name}") }
            val r = VaultEngine.importEntry(pwd, file) { }
            if (r.isSuccess) ok++ else {
                fail++
                AppLogger.e("Vault", "移入失败 ${item.name}", r.exceptionOrNull())
            }
        }
        VaultHolder.state.update {
            it.copy(busy = false, busyText = "", entries = VaultEngine.list())
        }
        showToast(if (fail == 0) "已移入隐私空间 $ok 项" else "移入完成：成功 $ok，失败 $fail")
        refresh(true)
        refresh(false)
    }
}

fun MainViewModel.exportFromVault(entry: VaultEntry) {
    val pwd = VaultHolder.password
    if (pwd.isBlank()) {
        showToast("请先解锁隐私空间")
        return
    }
    val target = leftPanel.value.currentUri?.path?.let(::File)
    if (target == null) {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        VaultHolder.state.update { it.copy(busy = true, busyText = "正在解密 ${entry.name}") }
        val r = VaultEngine.exportEntry(pwd, entry, target) { }
        VaultHolder.state.update { it.copy(busy = false, busyText = "") }
        r.onSuccess {
            showToast("已导出：${it.name}")
            refresh(true)
        }.onFailure {
            showToast("导出失败：${it.message}")
        }
    }
}

fun MainViewModel.changeVaultPassword(oldPw: String, newPw: String, confirm: String) {
    if (newPw.length < 4) {
        showToast("新密码至少 4 位")
        return
    }
    if (newPw != confirm) {
        showToast("两次输入的新密码不一致")
        return
    }
    viewModelScope.launch {
        VaultHolder.state.update { it.copy(busy = true, busyText = "正在用新密码重新加密…") }
        val r = VaultEngine.changePassword(oldPw, newPw) { done, total ->
            VaultHolder.state.update { it.copy(busyText = "正在重新加密 $done/$total") }
        }
        VaultHolder.state.update { it.copy(busy = false, busyText = "") }
        r.onSuccess { count ->
            VaultHolder.password = newPw
            VaultHolder.state.update { it.copy(entries = VaultEngine.list()) }
            AppLogger.i("Vault", "密码已更换，重加密 $count 项")
            showToast("密码已更换（$count 项已重新加密）")
        }.onFailure {
            AppLogger.e("Vault", "改密码失败", it)
            showToast("改密码失败：${it.message}")
        }
    }
}

fun MainViewModel.deleteVaultEntry(entry: VaultEntry) {
    VaultEngine.deleteEntry(entry)
    refreshVault()
    showToast("已删除：${entry.name}")
}

fun MainViewModel.destroyVault() {
    VaultEngine.destroy()
    VaultHolder.password = ""
    VaultHolder.state.value = com.ertyu.model.VaultState(visible = true, hasPassword = false)
    showToast("隐私空间已清空（不可恢复）")
    AppLogger.i("Vault", "隐私空间已销毁")
}

/** 编辑器内容另存到隐私空间（先写临时文件再导入） */
fun MainViewModel.saveEditorToVault(content: String, name: String) {
    if (com.ertyu.model.VaultHolder.password.isBlank()) {
        com.ertyu.model.VaultHolder.pendingImportFromText = name to content
        openVault()
        showToast("请先解锁隐私空间，解锁后自动另存")
        return
    }
    doSaveEditorToVault(content, name)
}

private fun MainViewModel.doSaveEditorToVault(content: String, name: String) {
    viewModelScope.launch {
        val app = getApplication<android.app.Application>()
        val tmp = java.io.File(app.cacheDir, "vault_save_${System.currentTimeMillis()}.txt")
        try {
            tmp.writeText(content, Charsets.UTF_8)
            val r = com.ertyu.engine.VaultEngine.importEntry(
                com.ertyu.model.VaultHolder.password, tmp
            )
            if (r.isSuccess) showToast("已另存到隐私空间：$name")
            else showToast("另存失败：${r.exceptionOrNull()?.message}")
        } finally {
            tmp.delete()
        }
    }
}

/** 图片查看器：移入隐私空间 */
fun MainViewModel.moveImageToVault(path: String, name: String) {
    val item = com.ertyu.model.FileItem(
        name, android.net.Uri.fromFile(java.io.File(path)).toString(),
        android.net.Uri.fromFile(java.io.File(path)), false, path
    )
    requestImportToVault(listOf(item))
}
