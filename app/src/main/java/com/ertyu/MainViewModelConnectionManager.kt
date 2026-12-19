package com.ertyu

import com.ertyu.engine.RemoteConnectionStore
import com.ertyu.model.SavedConnection
import kotlinx.coroutines.flow.MutableStateFlow

object ConnectionManagerHolder {
    val visible = MutableStateFlow(false)
}

fun MainViewModel.openConnectionManager() {
    ConnectionManagerHolder.visible.value = true
}

fun MainViewModel.closeConnectionManager() {
    ConnectionManagerHolder.visible.value = false
}

fun MainViewModel.addSavedConnection(c: SavedConnection) {
    RemoteConnectionStore.add(getApplication(), c)
    showToast("已保存连接：${c.name}")
}

fun MainViewModel.removeSavedConnection(name: String) {
    RemoteConnectionStore.remove(getApplication(), name)
    showToast("已删除连接：$name")
}

/** 点击已保存连接：把参数预填到对应协议的 Screen 状态并打开（密码需重新输入） */
fun MainViewModel.openSavedConnection(c: SavedConnection) {
    closeConnectionManager()
    when (c.type) {
        SavedConnection.Type.SFTP -> {
            com.ertyu.model.SftpHolder.state.value = com.ertyu.model.SftpState(
                visible = true, host = c.host, port = c.port, user = c.user,
                useKey = c.keyPath.isNotBlank(), keyPath = c.keyPath
            )
        }
        SavedConnection.Type.FTP -> {
            com.ertyu.model.FtpHolder.state.value = com.ertyu.model.FtpState(
                visible = true, host = c.host, port = c.port, user = c.user
            )
        }
        SavedConnection.Type.WEBDAV -> {
            com.ertyu.model.WebDavClientHolder.state.value = com.ertyu.model.WebDavClientState(
                visible = true,
                url = "http://${c.host}:${c.port}/", user = c.user
            )
        }
    }
}
