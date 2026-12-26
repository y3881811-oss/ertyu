package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 列表是否显示图片/视频缩略图（独立 prefs，默认开） */
object ThumbnailPrefs {
    private const val PREF = "eyu_thumbnail_prefs"
    private const val KEY = "show"
    private val _show = MutableStateFlow(true)
    val show: StateFlow<Boolean> = _show

    fun init(context: Context) {
        _show.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getBoolean(KEY, true)
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        _show.value = value
    }
}
