package com.ertyu.engine

import android.content.Context
import com.ertyu.model.RecentItem
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 最近打开的文件（与“最近访问的目录”分开） */
object RecentFilesStore {
    private const val PREF = "eyu_recent_files"
    private const val KEY = "items"
    private const val MAX = 40

    val items = MutableStateFlow<List<RecentItem>>(emptyList())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return
            val arr = JSONArray(raw)
            val list = ArrayList<RecentItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val path = o.optString("path")
                if (path.isBlank()) continue
                list.add(RecentItem(path, o.optString("name"), o.optString("uri"), o.optLong("time")))
            }
            items.value = list.sortedByDescending { it.lastAccess }
        } catch (_: Exception) {
        }
    }

    fun add(file: File) {
        if (!file.isFile) return
        val item = RecentItem(file.absolutePath, file.name, android.net.Uri.fromFile(file).toString(), System.currentTimeMillis())
        val list = items.value.filterNot { it.path == item.path }.toMutableList()
        list.add(0, item)
        items.value = list.take(MAX)
        persist()
    }

    fun clear() {
        items.value = emptyList()
        persist()
    }

    private fun persist() {
        try {
            val arr = JSONArray()
            items.value.forEach {
                arr.put(JSONObject().put("path", it.path).put("name", it.name)
                    .put("uri", it.uriString).put("time", it.lastAccess))
            }
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY, arr.toString())?.apply()
        } catch (_: Exception) {
        }
    }
}
