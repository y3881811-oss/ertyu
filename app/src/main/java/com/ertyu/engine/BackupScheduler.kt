package com.ertyu.engine

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * 后台定时同步调度（WorkManager）。
 * 用一个 6 小时的周期任务检查备份任务是否到期；开关保存在本地。
 */
object BackupScheduler {
    private const val PREFS = "eyu_backup_schedule"
    private const val KEY_ENABLED = "enabled"
    private const val UNIQUE_NAME = "eyu_backup_sync"
    private const val PERIOD_HOURS = 6L

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) schedule(context) else cancel(context)
    }

    /** App 启动时调用：开关开着就确保任务已注册 */
    fun ensure(context: Context) {
        if (isEnabled(context)) schedule(context)
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BackupSyncWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
    }
}
