package com.ertyu.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

object BackupStore {
    private const val PREF = "eyu_backup"
    private const val KEY = "configs"

    val configs = MutableStateFlow<List<BackupConfig>>(emptyList())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        load()
    }

    private fun prefs() = appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun load() {
        val raw = prefs()?.getString(KEY, null) ?: return
        try {
            val arr = JSONArray(raw)
            val list = ArrayList<BackupConfig>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    BackupConfig(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        srcPath = o.optString("src"),
                        dstPath = o.optString("dst"),
                        intervalDays = o.optInt("interval", 1),
                        deleteExtras = o.optBoolean("deleteExtras", false),
                        lastRunMs = o.optLong("lastRun", 0L)
                    )
                )
            }
            configs.value = list
        } catch (_: Exception) {
        }
    }

    private fun save(list: List<BackupConfig>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("src", it.srcPath)
                    .put("dst", it.dstPath)
                    .put("interval", it.intervalDays)
                    .put("deleteExtras", it.deleteExtras)
                    .put("lastRun", it.lastRunMs)
            )
        }
        prefs()?.edit()?.putString(KEY, arr.toString())?.apply()
        configs.value = list
    }

    fun upsert(config: BackupConfig) {
        val list = configs.value.toMutableList()
        val idx = list.indexOfFirst { it.id == config.id }
        if (idx >= 0) list[idx] = config else list.add(0, config)
        save(list)
    }

    fun remove(id: String) = save(configs.value.filterNot { it.id == id })

    fun markRun(id: String, whenMs: Long = System.currentTimeMillis()) {
        save(configs.value.map { if (it.id == id) it.copy(lastRunMs = whenMs) else it })
    }

    fun due(nowMs: Long = System.currentTimeMillis()): List<BackupConfig> =
        configs.value.filter {
            it.intervalDays > 0 && (it.lastRunMs == 0L ||
                nowMs - it.lastRunMs >= it.intervalDays.toLong() * 24L * 3600_000L)
        }
}
