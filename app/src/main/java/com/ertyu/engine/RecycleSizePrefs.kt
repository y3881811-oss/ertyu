package com.ertyu.engine

import android.content.Context

/** 回收站按容量上限清理设置（独立新文件），0 表示不限制。 */
object RecycleSizePrefs {
    private const val PREF = "eyu_recycle_size"
    private const val KEY_MAX_BYTES = "max_bytes"

    fun getMaxBytes(context: Context): Long =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY_MAX_BYTES, 0L)

    fun setMaxBytes(context: Context, bytes: Long) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putLong(KEY_MAX_BYTES, bytes.coerceAtLeast(0L)).apply()
    }
}
