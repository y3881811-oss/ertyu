package com.ertyu.engine

import android.content.Context
import android.util.Base64
import com.ertyu.model.FileKindFilter
import com.ertyu.model.SavedSearch
import com.ertyu.model.SavedSearchHolder
import com.ertyu.model.SearchFilter

/**
 * 智能文件夹（保存的搜索）持久化，独立 prefs。
 * 每条记录用 Base64 编码的「name\tquery\troot\tkind\tminSize\tdays\tregex」存一行，避免分隔符冲突。
 */
object SavedSearchStore {
    private const val PREF = "eyu_saved_searches"
    private const val KEY = "items"
    private const val MAX = 100

    fun init(context: Context) {
        try {
            val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY, "") ?: ""
            SavedSearchHolder.items.value = raw.lines().mapNotNull { decode(it) }.take(MAX)
        } catch (_: Exception) {
        }
    }

    fun save(context: Context, list: List<SavedSearch>) {
        val limited = list.take(MAX)
        SavedSearchHolder.items.value = limited
        try {
            val raw = limited.joinToString("\n") { encode(it) }
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putString(KEY, raw).apply()
        } catch (_: Exception) {
        }
    }

    fun add(context: Context, item: SavedSearch) {
        val list = SavedSearchHolder.items.value.filterNot { it.name == item.name } + item
        save(context, list)
    }

    fun remove(context: Context, name: String) {
        save(context, SavedSearchHolder.items.value.filterNot { it.name == name })
    }

    private fun encode(s: SavedSearch): String {
        val f = s.filter
        val plain = listOf(
            s.name, s.query, s.rootPath, f.kind.name,
            f.minSizeMb.toString(), f.modifiedWithinDays.toString(),
            if (s.regex) "1" else "0"
        ).joinToString("\u0001")
        return Base64.encodeToString(plain.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun decode(line: String): SavedSearch? = try {
        val plain = String(Base64.decode(line, Base64.NO_WRAP), Charsets.UTF_8)
        val p = plain.split("\u0001")
        if (p.size < 7) null else SavedSearch(
            name = p[0],
            query = p[1],
            rootPath = p[2],
            filter = SearchFilter(
                kind = runCatching { FileKindFilter.valueOf(p[3]) }.getOrDefault(FileKindFilter.ALL),
                minSizeMb = p[4].toIntOrNull() ?: 0,
                modifiedWithinDays = p[5].toIntOrNull() ?: 0
            ),
            regex = p[6] == "1"
        )
    } catch (_: Exception) {
        null
    }
}
