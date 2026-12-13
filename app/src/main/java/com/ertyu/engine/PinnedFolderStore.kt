package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 置顶文件夹：独立于书签，钉在列表顶部 */
object PinnedFolderStore {
    private const val PREF = "eyu_pinned"
    private const val KEY = "paths"

    val pinned = MutableStateFlow<Set<String>>(emptySet())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            pinned.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getStringSet(KEY, emptySet())?.toSet() ?: emptySet()
        } catch (_: Exception) {
        }
    }

    private fun persist() {
        try {
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putStringSet(KEY, pinned.value)?.apply()
        } catch (_: Exception) {
        }
    }

    fun isPinned(path: String) = pinned.value.contains(path)

    fun toggle(path: String) {
        pinned.value = if (isPinned(path)) pinned.value - path else pinned.value + path
        persist()
    }

    fun remove(path: String) {
        pinned.value = pinned.value - path
        persist()
    }
}
