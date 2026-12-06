package com.ertyu.widget

import android.content.Context

/** 小组件选择的目录（按 appWidgetId 存） */
object DirShortcutPrefs {
    private const val PREF = "eyu_widget_dirs"
    fun save(context: Context, id: Int, path: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(id.toString(), path).apply()
    }
    fun get(context: Context, id: Int): String? =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(id.toString(), null)
    fun remove(context: Context, id: Int) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().remove(id.toString()).apply()
    }
}
