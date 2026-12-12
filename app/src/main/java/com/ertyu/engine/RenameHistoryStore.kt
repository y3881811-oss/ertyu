package com.ertyu.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class RenameRecord(val from: String, val to: String, val time: Long)

/** 批量重命名历史，支持一键撤销（按批次） */
object RenameHistoryStore {
    private const val PREF = "eyu_rename_history"
    private const val KEY = "batches"
    private const val MAX = 50

    val batches = kotlinx.coroutines.flow.MutableStateFlow<List<List<RenameRecord>>>(emptyList())
    private var ctx: Context? = null

    fun init(context: Context) {
        ctx = context.applicationContext
        val raw = prefs()?.getString(KEY, null) ?: return
        try {
            val arr = JSONArray(raw)
            val list = ArrayList<List<RenameRecord>>()
            for (i in 0 until arr.length()) {
                val ba = arr.getJSONArray(i)
                val batch = ArrayList<RenameRecord>()
                for (j in 0 until ba.length()) {
                    val o = ba.getJSONObject(j)
                    batch.add(RenameRecord(o.optString("from"), o.optString("to"), o.optLong("time")))
                }
                list.add(batch)
            }
            batches.value = list
        } catch (_: Exception) {
        }
    }

    private fun prefs() = ctx?.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun add(batch: List<RenameRecord>) {
        if (batch.isEmpty()) return
        val list = (listOf(batch) + batches.value).take(MAX)
        batches.value = list
        val arr = JSONArray()
        list.forEach { b ->
            val ba = JSONArray()
            b.forEach { r ->
                ba.put(JSONObject().put("from", r.from).put("to", r.to).put("time", r.time))
            }
            arr.put(ba)
        }
        prefs()?.edit()?.putString(KEY, arr.toString())?.apply()
    }

    fun undo(batch: List<RenameRecord>): Pair<Int, Int> {
        var ok = 0
        var fail = 0
        // 逆序撤销，避免路径冲突
        batch.reversed().forEach { r ->
            try {
                val from = File(r.to)
                val to = File(r.from)
                if (from.exists() && !to.exists()) {
                    from.parentFile?.mkdirs()
                    if (from.renameTo(to)) ok++ else fail++
                } else fail++
            } catch (_: Exception) {
                fail++
            }
        }
        batches.value = batches.value.filterNot { it === batch }
        prefs()?.edit()?.putString(
            KEY,
            org.json.JSONArray().let { arr ->
                batches.value.forEach { b ->
                    val ba = org.json.JSONArray()
                    b.forEach { r -> ba.put(JSONObject().put("from", r.from).put("to", r.to).put("time", r.time)) }
                    arr.put(ba)
                }
                arr.toString()
            }
        )?.apply()
        return ok to fail
    }
}
