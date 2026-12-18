package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 列表层「隐藏系统文件」开关（独立新文件，不改 AppSettings / SettingsStore）。
 * 开启后，文件列表里过滤掉常见的系统目录/文件（如 Android、DCIM、Download 等）。
 * 注意：这是「按名字过滤」的展示层开关，不影响磁盘真实文件，也不影响隐藏文件(点开头)逻辑。
 * 默认关闭，SharedPreferences 持久化；切换后立即影响下一次列表处理。
 */
object SystemFileFilter {
    private const val PREFS = "eyu_system_file_filter"
    private const val KEY_HIDE = "hide_system"

    private val _hide = MutableStateFlow(false)
    val hide: StateFlow<Boolean> = _hide

    /** 保守的系统级目录白名单（手机存储根目录下常见，按名字精确匹配，大小写不敏感） */
    private val SYSTEM_NAMES = setOf(
        "android", "dcim", "download", "documents", "movies", "music", "pictures",
        "alarms", "audiobooks", "podcasts", "ringtones", "notifications",
        "obb", "data", "cache", "intent", "media", "misc", "asec", "storage",
        "system", "bin", "sbin", "etc", "dev", "proc", "sys", "vendor", "root",
        "lost+found", ".android", ".system", ".vivo", ".oppo", ".miui", ".emui"
    )

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _hide.value = sp.getBoolean(KEY_HIDE, false)
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HIDE, value).apply()
        _hide.value = value
    }

    /** 该名字是否属于系统文件（隐藏开关开启时才由调用方决定是否过滤） */
    fun isSystemName(name: String): Boolean = name.lowercase() in SYSTEM_NAMES
}
