package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 文件星标（收藏）与「只看星标」过滤 */
object FileTagStore {
    private const val PREF = "eyu_tags"
    private const val KEY_STARS = "starred"
    private const val KEY_ONLY = "only_starred"

    val starred = MutableStateFlow<Set<String>>(emptySet())
    val onlyStarred = MutableStateFlow(false)

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            starred.value = sp.getStringSet(KEY_STARS, emptySet())?.toSet() ?: emptySet()
            onlyStarred.value = sp.getBoolean(KEY_ONLY, false)
        } catch (_: Exception) {
        }
    }

    fun isStarred(path: String): Boolean = starred.value.contains(path)

    fun setStarred(path: String, on: Boolean) {
        starred.value = if (on) starred.value + path else starred.value - path
        persistStars()
    }

    fun toggle(path: String) = setStarred(path, !isStarred(path))

    fun setOnlyStarred(value: Boolean) {
        onlyStarred.value = value
        try {
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putBoolean(KEY_ONLY, value)?.apply()
        } catch (_: Exception) {
        }
    }

    private fun persistStars() {
        try {
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putStringSet(KEY_STARS, starred.value)?.apply()
        } catch (_: Exception) {
        }
    }

    /** 路径失效时清理（可选） */
    fun prune(existing: (String) -> Boolean) {
        val kept = starred.value.filter(existing).toSet()
        if (kept.size != starred.value.size) {
            starred.value = kept
            persistStars()
        }
    }
}
