package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** 文件名按自然顺序排（file2 排在 file10 前） */
object NaturalSortPrefs {
    private const val PREF = "eyu_natural_sort"
    private const val KEY = "enabled"
    val enabled = MutableStateFlow(false)

    fun init(context: Context) {
        try {
            enabled.value = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getBoolean(KEY, false)
        } catch (_: Exception) {
        }
    }

    fun set(context: Context, value: Boolean) {
        enabled.value = value
        try {
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY, value).apply()
        } catch (_: Exception) {
        }
    }

    /** 把字符串拆成数字段与非数字段，数字按数值比较 */
    fun key(s: String): List<Comparable<*>> {
        val out = ArrayList<Comparable<*>>()
        val regex = Regex("(\\d+)")
        var last = 0
        for (m in regex.findAll(s)) {
            if (m.range.first > last) out.add(s.substring(last, m.range.first).lowercase())
            out.add(m.value.toLongOrNull() ?: 0L)
            last = m.range.last + 1
        }
        if (last < s.length) out.add(s.substring(last).lowercase())
        return out
    }

    fun compare(a: String, b: String): Int {
        val ka = key(a)
        val kb = key(b)
        for (i in 0 until minOf(ka.size, kb.size)) {
            val x = ka[i]
            val y = kb[i]
            @Suppress("UNCHECKED_CAST")
            val c = if (x is Long && y is Long) x.compareTo(y)
            else x.toString().compareTo(y.toString())
            if (c != 0) return c
        }
        return ka.size.compareTo(kb.size)
    }
}
