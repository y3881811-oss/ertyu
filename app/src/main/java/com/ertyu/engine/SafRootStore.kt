package com.ertyu.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

data class SafRoot(val name: String, val uri: Uri)

/**
 * 通用 SAF 授权目录管理：可保存多个已授权目录树（Termux Home、其它支持 SAF 的 App 目录等）。
 * 兼容旧版单条 Termux 键（首次读取自动迁移）。
 */
object SafRootStore {
    private const val PREF = "eyu_saf_roots"
    private const val KEY_TERMUX = "termux_tree"
    private const val KEY_LIST = "roots"
    private const val DELIM = "\u0001"

    fun all(context: Context): List<SafRoot> {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val persisted = context.contentResolver.persistedUriPermissions
        val valid = persisted.filter { it.isReadPermission }.map { it.uri }.toSet()
        var raw = sp.getString(KEY_LIST, "") ?: ""
        // 旧版 Termux 单条迁移（不递归调用 add）
        val legacy = sp.getString(KEY_TERMUX, null)
        if (legacy != null) {
            val u = Uri.parse(legacy)
            if (u in valid && !raw.contains(u.toString())) {
                val entry = "Termux Home\u0002$u"
                raw = if (raw.isBlank()) entry else raw + DELIM + entry
                sp.edit().putString(KEY_LIST, raw).apply()
            }
            sp.edit().remove(KEY_TERMUX).apply()
        }
        return raw.split(DELIM).filter { it.isNotBlank() }.mapNotNull { line ->
            val parts = line.split("\u0002", limit = 2)
            if (parts.size != 2) return@mapNotNull null
            val uri = Uri.parse(parts[1])
            if (uri in valid && providerAvailable(context, uri)) SafRoot(parts[0], uri) else null
        }
    }

    /** 检查 SAF URI 的 authority 对应的 provider 是否安装可用 */
    fun providerAvailable(context: Context, uri: Uri): Boolean {
        val authority = uri.authority ?: return false
        val info = context.packageManager.resolveContentProvider(authority, 0) ?: return false
        return info.enabled
    }

    fun add(context: Context, name: String, uri: Uri) {
        val list = all(context).filterNot { it.uri == uri } + SafRoot(name, uri)
        save(context, list)
    }

    fun remove(context: Context, uri: Uri) {
        save(context, all(context).filterNot { it.uri == uri })
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    fun loadTermux(context: Context): Uri? =
        all(context).firstOrNull { it.name == "Termux Home" }?.uri

    private fun save(context: Context, list: List<SafRoot>) {
        val raw = list.joinToString(DELIM) { it.name + "\u0002" + it.uri.toString() }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_LIST, raw).apply()
    }
}
