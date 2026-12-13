package com.ertyu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ApkEditor
import com.ertyu.model.ApkEditHolder
import com.ertyu.model.ApkEntry
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** 从 APK 内部菜单发起：删除条目 */
fun MainViewModel.apkDeleteEntry(entry: ApkEntry) {
    val apk = File(_apkBrowserState.value.apkPath)
    viewModelScope.launch {
        ApkEditHolder.state.update { it.copy(busy = true, message = "正在删除…") }
        val r = ApkEditor.rewrite(apk, remove = setOf(entry.path))
        r.onSuccess {
            AppLogger.i("ApkEdit", "删除 ${entry.path} 成功")
            ApkEditHolder.state.update {
                it.copy(busy = false, message = "已删除：${entry.name}（需重新签名才能安装）", lastModifiedApk = apk.absolutePath)
            }
            showToast("已删除，需重新签名才能安装")
            reopenApkBrowser(apk)
        }.onFailure {
            ApkEditHolder.state.update { it.copy(busy = false, message = "删除失败：${it.message}") }
            showToast("删除失败：${it.message}")
        }
    }
}

/** 替换条目：把本地文件写入包内同名路径 */
fun MainViewModel.apkReplaceEntry(entry: ApkEntry, localFile: File) {
    val apk = File(_apkBrowserState.value.apkPath)
    if (!localFile.isFile) { showToast("本地文件不存在"); return }
    viewModelScope.launch {
        ApkEditHolder.state.update { it.copy(busy = true, message = "正在替换…") }
        val r = ApkEditor.rewrite(apk, replace = mapOf(entry.path to localFile))
        r.onSuccess {
            AppLogger.i("ApkEdit", "替换 ${entry.path} 成功")
            ApkEditHolder.state.update {
                it.copy(busy = false, message = "已替换：${entry.name}（需重新签名）", lastModifiedApk = apk.absolutePath)
            }
            showToast("已替换，需重新签名才能安装")
            reopenApkBrowser(apk)
        }.onFailure {
            ApkEditHolder.state.update { it.copy(busy = false, message = "替换失败：${it.message}") }
            showToast("替换失败：${it.message}")
        }
    }
}

/** 往 APK 添加文件（包内路径 = 当前目录 + 文件名） */
fun MainViewModel.apkAddFiles(files: List<File>, currentDir: String) {
    val apk = File(_apkBrowserState.value.apkPath)
    if (files.isEmpty()) return
    viewModelScope.launch {
        ApkEditHolder.state.update { it.copy(busy = true, message = "正在添加…") }
        val add = files.filter { it.isFile }.map { it to currentDir.trimEnd('/') + "/" + it.name }
        val r = ApkEditor.rewrite(apk, add = add)
        r.onSuccess {
            AppLogger.i("ApkEdit", "添加 ${add.size} 个文件成功")
            ApkEditHolder.state.update {
                it.copy(busy = false, message = "已添加 ${add.size} 个文件（需重新签名）", lastModifiedApk = apk.absolutePath)
            }
            showToast("已添加，需重新签名才能安装")
            reopenApkBrowser(apk)
        }.onFailure {
            ApkEditHolder.state.update { it.copy(busy = false, message = "添加失败：${it.message}") }
            showToast("添加失败：${it.message}")
        }
    }
}

private fun MainViewModel.reopenApkBrowser(apk: File) {
    val item = com.ertyu.model.FileItem(
        name = apk.name,
        uriString = android.net.Uri.fromFile(apk).toString(),
        uri = android.net.Uri.fromFile(apk),
        isDirectory = false,
        path = apk.absolutePath
    )
    openApkBrowser(apkBrowserSourceIsLeft, item)
}

fun MainViewModel.closeApkEditMessage() {
    ApkEditHolder.state.update { it.copy(message = "") }
}
