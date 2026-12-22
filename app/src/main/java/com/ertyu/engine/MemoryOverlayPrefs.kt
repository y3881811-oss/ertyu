package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 应用内内存浮窗开关（只在本 App 内显示，无需 SYSTEM_ALERT_WINDOW 权限） */
object MemoryOverlayPrefs {
    private const val PREF = "eyu_memory_overlay"
    private const val KEY = "show"
    private val _show = MutableStateFlow(false)
    val show: StateFlow<Boolean> = _show

    fun init(context: Context) {
        _show.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        _show.value = value
    }
}
