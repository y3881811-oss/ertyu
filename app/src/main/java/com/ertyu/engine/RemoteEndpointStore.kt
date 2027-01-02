package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** 网络位置协议类型 */
enum class RemoteProtocol(val label: String) {
    SMB("SMB"),
    SFTP("SFTP"),
    FTP("FTP"),
    WEBDAV("WebDAV")
}

/** 一个可保存的网络位置（不持久化密码，密码只在本次会话内存中） */
data class RemoteEndpoint(
    val id: String,
    val name: String,
    val protocol: RemoteProtocol,
    val host: String,
    val port: Int = 0,
    val user: String = "",
    val share: String = "",
    val keyPath: String = ""
) {
    /** 用于列表展示的地址 */
    val address: String
        get() = when (protocol) {
            RemoteProtocol.WEBDAV -> host
            else -> if (port > 0) "$host:$port" else host
        }
}

/**
 * 网络位置配置存储（独立新文件）。
 * 配置持久化到 SharedPreferences；密码/密钥口令只存内存，App 退出后需要重新输入。
 */
object RemoteEndpointStore {
    private const val PREF = "eyu_remote_endpoints"
    private const val KEY = "list"

    private var appContext: Context? = null

    val endpoints = MutableStateFlow<List<RemoteEndpoint>>(emptyList())

    /** 内存中的密码 / 密钥口令（按 endpoint id） */
    private val secrets = mutableMapOf<String, String>()
    private val keyPassphrases = mutableMapOf<String, String>()
    /** 正在使用的 SFTP 会话（按 endpoint id） */
    private val sftpSessions = mutableMapOf<String, SftpSession>()
    /** FTP 当前连接对应哪个 endpoint（FtpClientEngine 是单例连接） */
    private var activeFtpId: String? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        load()
    }

    private fun prefs() = appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun load() {
        val raw = prefs()?.getString(KEY, null) ?: return
        try {
            val arr = JSONArray(raw)
            val list = ArrayList<RemoteEndpoint>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    RemoteEndpoint(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        protocol = runCatching {
                            RemoteProtocol.valueOf(o.optString("protocol"))
                        }.getOrDefault(RemoteProtocol.SFTP),
                        host = o.optString("host"),
                        port = o.optInt("port", 0),
                        user = o.optString("user"),
                        share = o.optString("share"),
                        keyPath = o.optString("keyPath")
                    )
                )
            }
            endpoints.value = list
        } catch (_: Exception) {
        }
    }

    private fun persist(list: List<RemoteEndpoint>) {
        endpoints.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("protocol", it.protocol.name)
                    .put("host", it.host)
                    .put("port", it.port)
                    .put("user", it.user)
                    .put("share", it.share)
                    .put("keyPath", it.keyPath)
            )
        }
        prefs()?.edit()?.putString(KEY, arr.toString())?.apply()
    }

    fun add(ep: RemoteEndpoint) {
        persist(endpoints.value.filterNot { it.id == ep.id } + ep)
    }

    fun update(ep: RemoteEndpoint) {
        persist(endpoints.value.map { if (it.id == ep.id) ep else it })
    }

    fun remove(id: String) {
        persist(endpoints.value.filterNot { it.id == id })
        clearRuntime(id)
    }

    fun byId(id: String): RemoteEndpoint? = endpoints.value.firstOrNull { it.id == id }

    /** 生成唯一 id */
    fun newId(): String = "ep" + System.currentTimeMillis().toString(36) + (100..999).random()

    // ==================== 运行时凭据 ====================

    fun setSecret(id: String, password: String, keyPassphrase: String = "") {
        secrets[id] = password
        if (keyPassphrase.isNotEmpty()) keyPassphrases[id] = keyPassphrase
    }

    fun passwordOf(id: String): String = secrets[id].orEmpty()

    fun passphraseOf(id: String): String = keyPassphrases[id].orEmpty()

    fun hasSecret(id: String): Boolean = secrets.containsKey(id)

    // ==================== SFTP 会话缓存 ====================

    fun sftpSession(id: String): SftpSession? = sftpSessions[id]

    fun putSftpSession(id: String, session: SftpSession) {
        sftpSessions[id] = session
    }

    fun dropSftpSession(id: String) {
        sftpSessions.remove(id)?.let { runCatching { it.close() } }
    }

    fun activeFtpId(): String? = activeFtpId

    fun setActiveFtpId(id: String?) {
        activeFtpId = id
    }

    /** 清掉某个网络位置的会话/凭据（编辑配置后需要重新连接） */
    fun clearRuntime(id: String) {
        secrets.remove(id)
        keyPassphrases.remove(id)
        dropSftpSession(id)
        if (activeFtpId == id) {
            FtpClientEngine.disconnect()
            activeFtpId = null
        }
    }

    fun clearAllRuntime() {
        secrets.clear()
        keyPassphrases.clear()
        sftpSessions.values.forEach { runCatching { it.close() } }
        sftpSessions.clear()
        FtpClientEngine.disconnect()
        activeFtpId = null
    }
}
