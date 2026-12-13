package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.BackupConfig
import com.ertyu.engine.BackupEngine
import com.ertyu.engine.BackupStore
import com.ertyu.model.BackupHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun MainViewModel.openBackup() {
    BackupHolder.state.value = com.ertyu.model.BackupState(visible = true)
}

fun MainViewModel.closeBackup() {
    BackupHolder.state.value = com.ertyu.model.BackupState()
}

fun MainViewModel.saveBackupConfig(
    name: String,
    srcPath: String,
    dstPath: String,
    intervalDays: Int,
    deleteExtras: Boolean
) {
    if (srcPath.isBlank() || dstPath.isBlank()) {
        showToast("源目录和目标目录都要填")
        return
    }
    val existing = BackupStore.configs.value.firstOrNull { it.srcPath == srcPath && it.dstPath == dstPath }
    BackupStore.upsert(
        BackupConfig(
            id = existing?.id ?: System.currentTimeMillis().toString(36),
            name = name.ifBlank { srcPath.substringAfterLast('/') },
            srcPath = srcPath,
            dstPath = dstPath,
            intervalDays = intervalDays,
            deleteExtras = deleteExtras,
            lastRunMs = existing?.lastRunMs ?: 0L
        )
    )
    showToast("备份任务已保存")
}

fun MainViewModel.removeBackupConfig(id: String) {
    BackupStore.remove(id)
    showToast("已删除备份任务")
}

fun MainViewModel.runBackupNow(config: BackupConfig) {
    if (BackupHolder.state.value.busy) {
        showToast("已有备份在跑")
        return
    }
    viewModelScope.launch {
        BackupHolder.state.update { it.copy(busy = true, progressText = "准备中…") }
        val r = BackupEngine.run(config) { done, total, cur ->
            BackupHolder.state.update { it.copy(progressText = "备份 $done/$total  $cur") }
        }
        BackupHolder.state.update { it.copy(busy = false, progressText = "") }
        r.onSuccess { res ->
            BackupStore.markRun(config.id)
            AppLogger.i("Backup", "备份完成：复制 ${res.copied}，跳过 ${res.skipped}，删除 ${res.deleted}，失败 ${res.failed}")
            showToast(
                if (res.failed == 0) "备份完成：复制 ${res.copied}，跳过 ${res.skipped}"
                else "备份完成但有 ${res.failed} 个失败"
            )
        }.onFailure {
            AppLogger.e("Backup", "备份失败 ${config.name}", it)
            showToast("备份失败：${it.message}")
        }
    }
}

/** App 启动时跑一次到期任务 */
fun MainViewModel.runDueBackups() {
    viewModelScope.launch {
        val due = BackupStore.due()
        if (due.isEmpty()) return@launch
        AppLogger.i("Backup", "有 ${due.size} 个备份任务到期")
        due.forEach { cfg ->
            val r = BackupEngine.run(cfg)
            r.onSuccess {
                BackupStore.markRun(cfg.id)
                AppLogger.i("Backup", "到期任务完成：${cfg.name}")
            }.onFailure {
                AppLogger.e("Backup", "到期任务失败：${cfg.name}", it)
            }
        }
    }
}
