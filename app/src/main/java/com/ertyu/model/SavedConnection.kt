package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 一条已保存的远程连接（不保存密码，只存地址/账号/密钥路径，密码每次重输） */
data class SavedConnection(
    val name: String,
    val type: Type,
    val host: String,
    val port: Int,
    val user: String,
    val keyPath: String = ""
) {
    enum class Type(val label: String) { SFTP("SFTP"), FTP("FTP"), WEBDAV("WebDAV") }
    val endpoint: String get() = "$user@$host:$port"
}

object SavedConnectionHolder {
    val items = MutableStateFlow<List<SavedConnection>>(emptyList())
}
