package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** App 内文本复制历史（系统后台读剪贴板受限，所以只在 App 内复制时主动记录） */
object ClipboardHistory {
    private const val PREF = "eyu_clip_history"
    private const val KEY = "items"
    private const val MAX = 50

    data class Item(val text: String, val timeMs: Long)

    val items = MutableStateFlow<List<Item>>(emptyList())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY, null) ?: return
            items.value = raw.split("\u0001").filter { it.isNotBlank() }
                .mapNotNull { part ->
                    val idx = part.indexOf('\u0002')
                    if (idx > 0) {
                        val t = part.substring(0, idx).toLongOrNull() ?: 0L
                        Item(part.substring(idx + 1), t)
                    } else null
                }
        } catch (_: Exception) {
        }
    }

    fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val current = items.value
        // 去掉重复项，最新放前面
        val list = (current.filterNot { it.text == trimmed } + Item(trimmed, System.currentTimeMillis()))
            .sortedByDescending { it.timeMs }
            .take(MAX)
        items.value = list
        persist()
    }

    fun remove(item: Item) {
        items.value = items.value.filterNot { it.text == item.text && it.timeMs == item.timeMs }
        persist()
    }

    fun clear() {
        items.value = emptyList()
        persist()
    }

    private fun persist() {
        try {
            val raw = items.value.joinToString("\u0001") { "${it.timeMs}\u0002${it.text}" }
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY, raw)?.apply()
        } catch (_: Exception) {
        }
    }
}
