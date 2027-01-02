package com.ertyu

import com.ertyu.engine.TaskCenter
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.UpdateDownloader
import com.ertyu.engine.UpdateVerifier
import com.ertyu.model.UpdateDownloadHolder
import com.ertyu.model.UpdateDownloadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private object UpdateJobs {
    var job: Job? = null
}

/** 内置下载更新：SHA256 校验 + 签名校验通过后才触发系统安装 */
fun MainViewModel.startUpdateDownload(url: String) {
    if (UpdateDownloadHolder.state.value.visible &&
        !UpdateDownloadHolder.state.value.done &&
        UpdateDownloadHolder.state.value.error == null
    ) {
        showToast("正在下载更新，请稍候")
        return
    }
    UpdateJobs.job?.cancel()

    val app = getApplication<android.app.Application>()
    val dir = File(app.cacheDir, "updates").apply { mkdirs() }
    val fileName = url.substringBefore('?').substringAfterLast('/').ifBlank { "update.apk" }
    val dest = File(dir, fileName)

    // 当前选中节点排最前，其余节点作为备用（直连放最后），失败自动切换
    val (selectedPrefix, baseUrl) = splitUpdateProxy(url)
    val allPrefixes = (downloadProxies + extraDownloadProxies).map { it.first }.distinct()
    val fallbackPrefixes = allPrefixes.filter { it.isNotEmpty() && it != selectedPrefix } + listOf("")
    val candidates = (listOf(selectedPrefix) + fallbackPrefixes).distinct()
        .map { if (it.isEmpty()) baseUrl else "$it$baseUrl" }

    // 顺手清掉上几次留下的旧包/半包，只保留本次要下的文件
    com.ertyu.engine.UpdateCacheCleaner.clean(app, keep = dest)

    AppLogger.i("Update", "开始下载更新: ${candidates.first()}")
    com.ertyu.engine.UpdatePause.paused = false
    com.ertyu.engine.UpdatePause.cancelled = false
    UpdateDownloadHolder.state.value = UpdateDownloadState(visible = true, phase = "连接中…")
    val taskId = TaskCenter.start("更新 ${fileName}", "更新", null)

    fun fail(message: String) {
        TaskCenter.finish(taskId, false, message)
        AppLogger.e("Update", "更新失败: $message")
        UpdateDownloadHolder.state.update { it.copy(phase = "失败", error = message) }
        showToast("更新失败：$message")
    }

    UpdateJobs.job = viewModelScope.launch {
        try {
            fun sumsUrlOf(target: String): String =
                target.substringBefore('?').substringBeforeLast('/') + "/SHA256SUMS.txt"

            // 1) 取校验和（当前节点拿不到不致命：下载成功后再用成功的节点补取，仍有签名校验兜底）
            var expected: String? = UpdateDownloader.fetchText(sumsUrlOf(candidates.first()))
                ?.let { UpdateVerifier.parseSums(it)[fileName] }
            if (expected != null) {
                AppLogger.i("Update", "已获取 SHA256: $expected")
            } else {
                AppLogger.i("Update", "当前节点未取到 SHA256SUMS.txt，下载后再补取")
            }

            // 2) 下载：当前节点失败自动切换下一个节点
            var lastError: String? = null
            var okUrl: String? = null
            for ((index, candidate) in candidates.withIndex()) {
                if (index > 0) {
                    UpdateDownloadHolder.state.update {
                        it.copy(
                            phase = "切换备用节点（${index + 1}/${candidates.size}）…",
                            downloaded = 0, total = 0, percent = 0
                        )
                    }
                    AppLogger.i("Update", "尝试备用节点（${index + 1}/${candidates.size}）: $candidate")
                    cleanUpdatePartials(dest)
                }
                UpdateDownloadHolder.state.update { it.copy(phase = "下载中…") }
                val dl = UpdateDownloader.download(candidate, dest) { done, total ->
                    if (com.ertyu.engine.UpdatePause.cancelled) return@download
                    val safeDone = done.coerceAtMost(total)
                    UpdateDownloadHolder.state.update {
                        it.copy(
                            phase = "下载中…",
                            downloaded = safeDone,
                            total = total,
                            percent = if (total > 0) ((safeDone * 100) / total).toInt().coerceIn(0, 100) else 0
                        )
                    }
                }
                if (dl.isSuccess) {
                    okUrl = candidate
                    break
                }
                val ex = dl.exceptionOrNull()
                if (ex is com.ertyu.engine.UpdateCancelledException || com.ertyu.engine.UpdatePause.cancelled) {
                    AppLogger.i("Update", "用户取消下载")
                    TaskCenter.finish(taskId, false, "已取消")
                    UpdateDownloadHolder.state.update { it.copy(phase = "已取消", error = null) }
                    return@launch
                }
                if (ex is kotlinx.coroutines.CancellationException) throw ex
                lastError = ex?.message ?: "下载失败"
                AppLogger.e("Update", "节点失败：$candidate（$lastError）")
                cleanUpdatePartials(dest)
            }
            if (okUrl == null) {
                fail(lastError ?: "下载失败")
                return@launch
            }
            AppLogger.i("Update", "下载完成: ${dest.name}（${ItemSizeEngine.format(dest.length())}）")

            // 2.5) 当前节点没拿到校验和时，用下载成功的节点再取一次
            if (expected == null) {
                expected = UpdateDownloader.fetchText(sumsUrlOf(okUrl))
                    ?.let { UpdateVerifier.parseSums(it)[fileName] }
                if (expected != null) AppLogger.i("Update", "已获取 SHA256: $expected")
                else AppLogger.i("Update", "未取到 SHA256SUMS.txt，仅做签名校验")
            }

            // 3) SHA256
            UpdateDownloadHolder.state.update { it.copy(phase = "校验文件…") }
            val expectedSha = expected
            if (expectedSha != null) {
                val actual = UpdateVerifier.sha256Of(dest)
                if (actual == null || !actual.equals(expectedSha, ignoreCase = true)) {
                    dest.delete()
                    fail("SHA256 不一致，文件可能被篡改或下载不完整")
                    return@launch
                }
                AppLogger.i("Update", "SHA256 校验通过")
            } else {
                AppLogger.i("Update", "跳过 SHA256（未提供校验和）")
            }

            // 4) 签名必须与当前 App 一致（能挡住代理替换/二次打包）
            UpdateDownloadHolder.state.update { it.copy(phase = "校验签名…") }
            val (sigOk, detail) = UpdateVerifier.verifySignature(app, dest)
            AppLogger.i("Update", "签名校验: $detail")
            if (!sigOk) {
                dest.delete()
                fail("签名校验失败：$detail")
                return@launch
            }

            // 4.5) 安装前最后确认未被取消（防止阻塞 IO 把取消漏掉后仍触发安装）
            if (com.ertyu.engine.UpdatePause.cancelled) {
                AppLogger.i("Update", "安装前检测到取消，不触发安装")
                TaskCenter.finish(taskId, false, "已取消")
                UpdateDownloadHolder.state.update { it.copy(phase = "已取消", error = null) }
                return@launch
            }

            // 5) 触发安装（先记下目标版本，下次启动判断是否真的装上了）
            UpdateDownloadHolder.state.update { it.copy(phase = "启动安装…") }
            val targetCode = com.ertyu.engine.PendingInstall.apkVersionCode(app, dest)
            if (targetCode > 0) {
                com.ertyu.engine.PendingInstall.record(app, dest.absolutePath, targetCode)
            }
            val installed = triggerInstall(app, dest)
            if (!installed) {
                fail("无法启动安装程序")
                return@launch
            }
            AppLogger.i("Update", "已触发安装: ${dest.name}")
            TaskCenter.finish(taskId, true, "已启动安装")
            UpdateDownloadHolder.state.update { it.copy(phase = "已启动安装", done = true, percent = 100) }
        } catch (e: com.ertyu.engine.UpdateCancelledException) {
            AppLogger.i("Update", "用户取消下载")
            TaskCenter.finish(taskId, false, "已取消")
            UpdateDownloadHolder.state.update { it.copy(phase = "已取消", error = null) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            UpdateDownloadHolder.state.update { it.copy(phase = "已取消") }
            throw e
        } catch (e: Exception) {
            fail(e.message ?: "未知错误")
        } finally {
            UpdateJobs.job = null
        }
    }
}

fun MainViewModel.cancelUpdateDownload() {
    com.ertyu.engine.UpdatePause.cancelled = true
    com.ertyu.engine.UpdatePause.paused = false
    UpdateJobs.job?.cancel()
    UpdateJobs.job = null
    UpdateDownloadHolder.state.update { it.copy(phase = "已取消", done = true) }
}

fun MainViewModel.toggleUpdatePause() {
    val state = UpdateDownloadHolder.state.value
    if (!state.visible || state.done || state.error != null) return
    val next = !state.paused
    com.ertyu.engine.UpdatePause.paused = next
    UpdateDownloadHolder.state.update {
        it.copy(paused = next, phase = if (next) "已暂停" else "下载中…")
    }
    AppLogger.i("Update", if (next) "用户暂停下载" else "用户继续下载")
}

fun MainViewModel.dismissUpdateDownload() {
    com.ertyu.engine.UpdatePause.cancelled = true
    com.ertyu.engine.UpdatePause.paused = false
    UpdateJobs.job?.cancel()
    UpdateJobs.job = null
    UpdateDownloadHolder.state.value = UpdateDownloadState()
}

private fun triggerInstall(context: Context, apk: File): Boolean = try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    true
} catch (e: Exception) {
    AppLogger.e("Update", "启动安装失败", e)
    false
}

/** 把「代理前缀 + GitHub 地址」拆成 (前缀, 原始地址)；直连返回 "" */
private fun splitUpdateProxy(url: String): Pair<String, String> {
    for ((prefix, _) in downloadProxies + extraDownloadProxies) {
        if (prefix.isNotEmpty() && url.startsWith(prefix)) return prefix to url.removePrefix(prefix)
    }
    return "" to url
}

/** 切换下载节点前清掉上一个节点留下的半成品，避免不同节点分片混用 */
private fun cleanUpdatePartials(dest: File) {
    try { dest.delete() } catch (_: Exception) {}
    try { File(dest.parentFile, dest.name + ".part").delete() } catch (_: Exception) {}
    for (i in 0 until 4) {
        try { File(dest.parentFile, "${dest.name}.part.$i").delete() } catch (_: Exception) {}
    }
}
