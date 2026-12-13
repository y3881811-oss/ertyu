package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 文件大小单位制切换（独立新文件）。
 * false = 二进制（1024，KB/MB/GB，默认）；true = 十进制（1000，kB/MB/GB）。
 * 只影响 ItemSizeEngine.format 这一处统一格式化入口。
 */
object SizeUnitPrefs {
    private const val PREF = "eyu_size_unit"
    private const val KEY = "decimal"
    val decimal = MutableStateFlow(false)

    fun init(context: Context) {
        try {
            decimal.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, false)
        } catch (_: Exception) { }
    }

    fun set(context: Context, value: Boolean) {
        decimal.value = value
        try {
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        } catch (_: Exception) { }
    }

    private const val BINARY = 1024.0
    private const val DECIMAL = 1000.0

    /** 统一格式化：按当前单位制输出 */
    fun format(bytes: Long): String {
        val step = if (decimal.value) DECIMAL else BINARY
        val units = if (decimal.value) arrayOf("B", "kB", "MB", "GB", "TB") else arrayOf("B", "KB", "MB", "GB", "TB")
        if (bytes < step.toLong()) return "$bytes B"
        var value = bytes / step
        var i = 1
        while (value >= step && i < units.size - 1) {
            value /= step
            i++
        }
        val digits = if (i <= 2) 1 else 2
        return String.format(java.util.Locale.ROOT, "%.${digits}f ${units[i]}", value)
    }
}
