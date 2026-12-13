package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 编辑器自动保存延时（秒），0 = 关闭 */
object EditorAutoSavePrefs {
    private const val PREF = "eyu_editor_autosave"
    private const val KEY = "delay_sec"
    val DEFAULT = 3

    val delaySeconds = MutableStateFlow(DEFAULT)

    fun init(context: Context) {
        try {
            delaySeconds.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getInt(KEY, DEFAULT)
        } catch (_: Exception) {
        }
    }

    fun set(context: Context, seconds: Int) {
        val v = seconds.coerceIn(0, 300)
        delaySeconds.value = v
        try {
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putInt(KEY, v).apply()
        } catch (_: Exception) {
        }
    }
}
