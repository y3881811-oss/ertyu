package com.ertyu.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/** 保存 Termux Home 的 SAF 授权树 URI（带持久化权限，下次直接打开免重复选目录） */
object SafRootStore {
    private const val PREF = "eyu_saf_roots"
    private const val KEY_TERMUX = "termux_tree"

    fun saveTermux(context: Context, uri: Uri) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_TERMUX, uri.toString()).apply()
    }

    fun loadTermux(context: Context): Uri? {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_TERMUX, null) ?: return null
        return runCatching {
            val uri = Uri.parse(raw)
            // 确认持久化权限仍在
            val flags = context.contentResolver.getPersistedUriPermissions()
            if (flags.any { it.uri == uri && it.isReadPermission }) uri else null
        }.getOrNull()
    }

    fun clearTermux(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(KEY_TERMUX).apply()
    }
}
