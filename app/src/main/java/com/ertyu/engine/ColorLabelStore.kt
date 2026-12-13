package com.ertyu.engine

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow

/** 文件颜色标签：按路径存颜色名 */
object ColorLabelStore {
    private const val PREF = "eyu_color_labels"
    private const val KEY = "labels"

    val COLORS = listOf(
        "红" to Color(0xFFE53935),
        "橙" to Color(0xFFFB8C00),
        "黄" to Color(0xFFFDD835),
        "绿" to Color(0xFF43A047),
        "蓝" to Color(0xFF1E88E5),
        "紫" to Color(0xFF8E24AA)
    )

    val labels = MutableStateFlow<Map<String, String>>(emptyMap())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            labels.value = sp.all.filterValues { it is String }.mapValues { it.value as String }
        } catch (_: Exception) {
        }
    }

    private fun persist() {
        try {
            val sp = appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE) ?: return
            sp.edit().clear().apply {
                labels.value.forEach { (k, v) -> putString(k, v) }
            }.apply()
        } catch (_: Exception) {
        }
    }

    fun colorOf(name: String?): Color? = COLORS.firstOrNull { it.first == name }?.second

    fun get(path: String) = labels.value[path]

    fun set(path: String, name: String?) {
        labels.value = if (name == null) labels.value - path else labels.value + (path to name)
        persist()
    }
}
