package com.ertyu.engine

import android.content.Context

/**
 * 会话恢复：记录左右面板最后打开的目录路径与排序模式。
 * 独立 prefs；启动时 initDefaultDirs 读取，浏览时 openDirectory/setSortMode 写入。
 */
object SessionRestoreStore {
    private const val PREF = "eyu_session_restore"
    private const val KEY_LEFT = "left_path"
    private const val KEY_RIGHT = "right_path"
    private const val KEY_LEFT_SORT = "left_sort"
    private const val KEY_RIGHT_SORT = "right_sort"

    fun load(context: Context): SessionPaths {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return SessionPaths(
            left = sp.getString(KEY_LEFT, null),
            right = sp.getString(KEY_RIGHT, null),
            leftSort = sp.getInt(KEY_LEFT_SORT, -1),
            rightSort = sp.getInt(KEY_RIGHT_SORT, -1)
        )
    }

    fun savePath(context: Context?, isLeft: Boolean, path: String?) {
        if (context == null || path.isNullOrBlank()) return
        val key = if (isLeft) KEY_LEFT else KEY_RIGHT
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(key, path).apply()
    }

    fun saveSort(context: Context?, isLeft: Boolean, ordinal: Int) {
        if (context == null) return
        val key = if (isLeft) KEY_LEFT_SORT else KEY_RIGHT_SORT
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt(key, ordinal).apply()
    }

    data class SessionPaths(
        val left: String?, val right: String?,
        val leftSort: Int, val rightSort: Int
    )
}
