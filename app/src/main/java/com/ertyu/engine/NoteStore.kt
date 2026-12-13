package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

data class FileNote(val path: String, val text: String, val timeMs: Long)

/** 文件备注（按绝对路径存） */
object NoteStore {
    private const val PREF = "eyu_notes"
    private const val KEY = "notes"
    val notes = MutableStateFlow<Map<String, FileNote>>(emptyMap())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return
            val obj = JSONObject(raw)
            val map = HashMap<String, FileNote>()
            obj.keys().forEach { path ->
                val n = obj.getJSONObject(path)
                map[path] = FileNote(path, n.optString("text"), n.optLong("time"))
            }
            notes.value = map
        } catch (_: Exception) {
        }
    }

    fun set(path: String, text: String) {
        val trimmed = text.trim()
        val map = notes.value.toMutableMap()
        if (trimmed.isEmpty()) map.remove(path)
        else map[path] = FileNote(path, trimmed, System.currentTimeMillis())
        notes.value = map
        persist()
    }

    fun get(path: String): String? = notes.value[path]?.text

    fun delete(path: String) = set(path, "")

    private fun persist() {
        try {
            val obj = JSONObject()
            notes.value.forEach { (path, n) ->
                obj.put(path, JSONObject().put("text", n.text).put("time", n.timeMs))
            }
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY, obj.toString())?.apply()
        } catch (_: Exception) {
        }
    }
}
