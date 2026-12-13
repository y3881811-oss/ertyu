package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 列表左右滑动导航（右滑返回上级，左滑进入第一个文件夹） */
object SwipeNavPrefs {
    private const val PREF = "eyu_swipe_nav"
    private const val KEY = "enabled"
    val enabled = MutableStateFlow(false)

    fun init(context: Context) {
        try {
            enabled.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, false)
        } catch (_: Exception) { }
    }

    fun set(context: Context, value: Boolean) {
        enabled.value = value
        try {
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        } catch (_: Exception) { }
    }
}
