package com.ertyu.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * 后台定时同步任务：检查到期的备份配置并执行目录镜像备份。
 * 由 BackupScheduler 注册为每 6 小时一次的周期任务。
 */
class BackupSyncWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BackupStore.init(applicationContext)
            val due = BackupStore.due()
            if (due.isEmpty()) return Result.success()

            var failed = 0
            for (cfg in due) {
                val r = BackupEngine.run(cfg)
                r.onSuccess { res ->
                    BackupStore.markRun(cfg.id)
                    AppLogger.i(
                        "Backup",
                        "后台定时同步完成：${cfg.name}（复制 ${res.copied}，跳过 ${res.skipped}，删除 ${res.deleted}）"
                    )
                }.onFailure {
                    failed++
                    AppLogger.e("Backup", "后台定时同步失败：${cfg.name}", it)
                }
            }
            if (failed > 0) Result.retry() else Result.success()
        } catch (e: Exception) {
            AppLogger.e("Backup", "后台定时同步异常", e)
            Result.retry()
        }
    }
}
