package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 应用内语言：false 简体中文 / true English（仅覆盖主要界面，其余部分逐步补充） */
object LanguagePrefs {
    private const val PREFS = "eyu_language"
    private const val KEY_EN = "english"

    val english = MutableStateFlow(false)

    fun init(context: Context) {
        english.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_EN, false)
    }

    fun set(context: Context, en: Boolean) {
        english.value = en
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_EN, en).apply()
    }
}
