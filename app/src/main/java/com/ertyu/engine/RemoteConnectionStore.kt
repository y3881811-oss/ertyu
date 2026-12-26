package com.ertyu.engine

import android.content.Context
import android.util.Base64
import com.ertyu.model.SavedConnection
import com.ertyu.model.SavedConnectionHolder

/** 远程连接保存：独立 prefs，Base64 编码，不存密码。 */
object RemoteConnectionStore {
    private const val PREF = "eyu_saved_connections"
    private const val KEY = "items"

    fun init(context: Context) {
        try {
            SavedConnectionHolder.items.value = (context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY, "") ?: "").lines().mapNotNull { decode(it) }
        } catch (_: Exception) {
        }
    }

    fun save(context: Context, list: List<SavedConnection>) {
        SavedConnectionHolder.items.value = list
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, list.joinToString("\n") { encode(it) }).apply()
    }

    fun add(context: Context, c: SavedConnection) {
        val list = SavedConnectionHolder.items.value.filterNot { it.name == c.name } + c
        save(context, list)
    }

    fun remove(context: Context, name: String) {
        save(context, SavedConnectionHolder.items.value.filterNot { it.name == name })
    }

    private fun encode(c: SavedConnection): String = Base64.encodeToString(
        listOf(c.name, c.type.name, c.host, c.port.toString(), c.user, c.keyPath)
            .joinToString("\u0001").toByteArray(Charsets.UTF_8), Base64.NO_WRAP
    )

    private fun decode(line: String): SavedConnection? = try {
        val p = String(Base64.decode(line, Base64.NO_WRAP), Charsets.UTF_8).split("\u0001")
        if (p.size < 5) null else SavedConnection(
            name = p[0],
            type = runCatching { SavedConnection.Type.valueOf(p[1]) }
                .getOrDefault(SavedConnection.Type.SFTP),
            host = p[2], port = p[3].toIntOrNull() ?: 22, user = p[4],
            keyPath = p.getOrNull(5) ?: ""
        )
    } catch (_: Exception) {
        null
    }
}
