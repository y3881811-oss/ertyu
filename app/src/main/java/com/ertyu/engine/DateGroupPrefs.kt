package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 列表按日期分组显示 */
object DateGroupPrefs {
    private const val PREF = "eyu_date_group"
    private const val KEY = "enabled"
    val enabled = MutableStateFlow(false)

    fun init(context: Context) {
        try {
            enabled.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, false)
        } catch (_: Exception) { }
    }

    fun setEnabled(context: Context, value: Boolean) {
        enabled.value = value
        try {
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        } catch (_: Exception) { }
    }

    /** 按修改时间分组标题 */
    fun titleOf(mtime: Long, now: Long = System.currentTimeMillis()): String {
        if (mtime <= 0L) return "未知时间"
        val day = 24L * 3600 * 1000
        val today = now / day
        val d = mtime / day
        return when (today - d) {
            0L -> "今天"
            1L -> "昨天"
            in 2..6 -> "本周"
            in 7..29 -> "本月"
            else -> "更早"
        }
    }
}
