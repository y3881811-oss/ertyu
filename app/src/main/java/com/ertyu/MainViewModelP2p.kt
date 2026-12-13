package com.ertyu

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.BluetoothTransferEngine
import com.ertyu.engine.WifiDirectTransferEngine
import com.ertyu.model.P2pTransferHolder
import com.ertyu.model.P2pTransferState
import com.ertyu.model.PeerDevice
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** 点对点传输 ViewModel 扩展（独立新文件） */
private fun hasBtPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else true

private fun receiveDir(): File = File(
    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
    "EyuReceive"
)

fun MainViewModel.openP2p(paths: List<String> = emptyList()) {
    P2pTransferHolder.state.value = P2pTransferState(visible = true, selectedPaths = paths)
}

fun MainViewModel.closeP2p() {
    P2pTransferHolder.state.value = P2pTransferState()
}

fun MainViewModel.setP2pMode(mode: Int) {
    P2pTransferHolder.state.update {
        it.copy(mode = mode, devices = emptyList(), error = null, connected = false, peer = null)
    }
}

fun MainViewModel.refreshBluetoothDevices(context: Context) {
    if (!hasBtPermission(context)) {
        P2pTransferHolder.state.update { it.copy(error = "需要蓝牙连接权限，请先在系统设置里授予") }
        return
    }
    val list = BluetoothTransferEngine.pairedDevices(context)
    P2pTransferHolder.state.update {
        it.copy(devices = list, error = if (list.isEmpty()) "没有已配对的蓝牙设备，请先在系统蓝牙设置里配对" else null)
    }
}

fun MainViewModel.onWifiPeers(devices: List<PeerDevice>) {
    P2pTransferHolder.state.update { it.copy(devices = devices) }
}

fun MainViewModel.bluetoothReceive(context: Context) {
    if (!hasBtPermission(context)) {
        P2pTransferHolder.state.update { it.copy(error = "需要蓝牙连接权限") }
        return
    }
    if (P2pTransferHolder.state.value.receiving) return
    P2pTransferHolder.state.update { it.copy(receiving = true, error = null, busyText = "等待蓝牙设备连入…", progress = 0) }
    viewModelScope.launch {
        val r = BluetoothTransferEngine.acceptOnce(context, receiveDir()) { done, total, name ->
            val p = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
            P2pTransferHolder.state.update { it.copy(progress = p, busyText = "正在接收 $name（$p%）") }
        }
        r.onSuccess { path ->
            P2pTransferHolder.state.update {
                it.copy(receiving = false, busyText = "", progress = 100, error = null,
                    receivedCount = it.receivedCount + 1)
            }
            AppLogger.i("P2p", "蓝牙接收完成 $path")
            showToast("已接收：${File(path).name}")
        }.onFailure { e ->
            P2pTransferHolder.state.update { it.copy(receiving = false, busyText = "", error = e.message ?: "接收失败") }
        }
    }
}

fun MainViewModel.bluetoothSend(context: Context, device: PeerDevice) {
    if (!hasBtPermission(context)) {
        P2pTransferHolder.state.update { it.copy(error = "需要蓝牙连接权限") }
        return
    }
    val s = P2pTransferHolder.state.value
    val files = s.selectedPaths.map { File(it) }.filter { it.isFile }.map { it to it.name }
    if (files.isEmpty()) { showToast("请先在主面板选中要发送的文件"); return }
    if (s.sending) return
    P2pTransferHolder.state.update { it.copy(sending = true, error = null, busyText = "正在连接 ${device.name}…", progress = 0) }
    viewModelScope.launch {
        val r = BluetoothTransferEngine.send(context, device.address, files) { done, total, name ->
            val p = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
            P2pTransferHolder.state.update { it.copy(progress = p, busyText = "正在发送 $name（$p%）") }
        }
        r.onSuccess {
            P2pTransferHolder.state.update { it.copy(sending = false, busyText = "", progress = 100) }
            showToast("已发送 ${files.size} 个文件")
        }.onFailure { e ->
            P2pTransferHolder.state.update { it.copy(sending = false, busyText = "", error = e.message ?: "发送失败") }
        }
    }
}

fun MainViewModel.wifiDirectConnect(context: Context, device: PeerDevice) {
    val s = P2pTransferHolder.state.value
    val files = s.selectedPaths.map { File(it) }.filter { it.isFile }.map { it to it.name }
    if (files.isEmpty() && !s.receiving) { showToast("请先选中要发送的文件，或点接收"); return }
    val channel = WifiDirectTransferEngine.channel(context)
    if (channel == null) {
        P2pTransferHolder.state.update { it.copy(error = "设备不支持 WiFi Direct") }
        return
    }
    P2pTransferHolder.state.update { it.copy(error = null, busyText = "正在连接 ${device.name}…", connected = false, peer = device) }
    viewModelScope.launch {
        val cr = WifiDirectTransferEngine.connect(context, channel, device.address)
        if (cr.isFailure) {
            P2pTransferHolder.state.update { it.copy(busyText = "", error = cr.exceptionOrNull()?.message ?: "连接失败") }
            return@launch
        }
        val info = WifiDirectTransferEngine.connectionInfo(context, channel).getOrNull()
        if (info == null) {
            P2pTransferHolder.state.update { it.copy(busyText = "", error = "无法获取连接信息") }
            return@launch
        }
        P2pTransferHolder.state.update { it.copy(connected = true) }
        if (info.isGroupOwner) {
            // 组主：开服务接收
            P2pTransferHolder.state.update { it.copy(receiving = true, busyText = "等待对方发送…") }
            val r = WifiDirectTransferEngine.receiveAsOwner(receiveDir()) { done, total, name ->
                val p = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                P2pTransferHolder.state.update { it.copy(progress = p, busyText = "正在接收 $name（$p%）") }
            }
            r.onSuccess { path ->
                P2pTransferHolder.state.update { it.copy(receiving = false, busyText = "", progress = 100, receivedCount = it.receivedCount + 1) }
                showToast("已接收：${File(path).name}")
            }.onFailure { e ->
                P2pTransferHolder.state.update { it.copy(receiving = false, busyText = "", error = e.message ?: "接收失败") }
            }
        } else {
            val host = info.groupOwnerAddress?.hostAddress
            if (host == null) {
                P2pTransferHolder.state.update { it.copy(busyText = "", error = "找不到组主地址") }
                return@launch
            }
            P2pTransferHolder.state.update { it.copy(sending = true, busyText = "正在发送…") }
            val r = WifiDirectTransferEngine.sendAsClient(host, files) { done, total, name ->
                val p = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                P2pTransferHolder.state.update { it.copy(progress = p, busyText = "正在发送 $name（$p%）") }
            }
            r.onSuccess {
                P2pTransferHolder.state.update { it.copy(sending = false, busyText = "", progress = 100) }
                showToast("已发送 ${files.size} 个文件")
            }.onFailure { e ->
                P2pTransferHolder.state.update { it.copy(sending = false, busyText = "", error = e.message ?: "发送失败") }
            }
        }
    }
}
