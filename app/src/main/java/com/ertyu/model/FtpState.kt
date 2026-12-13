package com.ertyu.model

import com.ertyu.engine.RemoteEntry
import kotlinx.coroutines.flow.MutableStateFlow

/** FTP 客户端状态（独立新文件），仿 SftpState */
data class FtpState(
    val visible: Boolean = false,
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val host: String = "",
    val port: Int = 21,
    val user: String = "",
    val path: String = "/",
    val entries: List<RemoteEntry> = emptyList(),
    val loading: Boolean = false,
    val busyText: String = "",
    val error: String? = null
)

object FtpHolder {
    val state = MutableStateFlow(FtpState())
}
