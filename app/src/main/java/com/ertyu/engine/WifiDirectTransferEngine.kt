@file:Suppress("MissingPermission")
package com.ertyu.engine

import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.coroutines.resume

/** WiFi Direct 点对点传输引擎（独立新文件）。发现设备由 Screen 的广播接收器完成。 */
object WifiDirectTransferEngine {
    private const val PORT = 8899

    fun manager(context: Context): WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager

    fun channel(context: Context): WifiP2pManager.Channel? =
        manager(context)?.initialize(context, Looper.getMainLooper(), null)

    fun deviceStatusText(status: Int): String = when (status) {
        WifiP2pDevice.AVAILABLE -> "可用"
        WifiP2pDevice.INVITED -> "邀请中"
        WifiP2pDevice.CONNECTED -> "已连接"
        WifiP2pDevice.UNAVAILABLE -> "不可用"
        else -> "其他"
    }

    fun discover(context: Context, channel: WifiP2pManager.Channel, onResult: (Boolean) -> Unit) {
        manager(context)?.discoverPeers(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { onResult(true) }
            override fun onFailure(reason: Int) { onResult(false) }
        })
    }

    suspend fun connect(context: Context, channel: WifiP2pManager.Channel, address: String): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            val cfg = WifiP2pConfig().apply { deviceAddress = address }
            manager(context)?.connect(channel, cfg, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { if (cont.isActive) cont.resume(Result.success(Unit)) }
                override fun onFailure(reason: Int) {
                    if (cont.isActive) cont.resume(Result.failure(Exception("连接失败，原因码 $reason")))
                }
            }) ?: run { if (cont.isActive) cont.resume(Result.failure(Exception("设备不支持 WiFi Direct"))) }
        }

    suspend fun connectionInfo(context: Context, channel: WifiP2pManager.Channel): Result<WifiP2pInfo> =
        suspendCancellableCoroutine { cont ->
            manager(context)?.requestConnectionInfo(channel) { info ->
                if (cont.isActive) cont.resume(Result.success(info))
            } ?: run { if (cont.isActive) cont.resume(Result.failure(Exception("无法获取连接信息"))) }
        }

    /** 组主：开服务等待客户端连入并接收一个文件 */
    suspend fun receiveAsOwner(
        saveDir: File,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val server = ServerSocket(PORT)
            val socket = server.accept()
            server.close()
            val input = socket.getInputStream()
            val path = P2pProtocol.receiveOneWithProgress(input, saveDir, onProgress)
            try { input.close() } catch (_: Exception) {}
            socket.close()
            if (path != null) Result.success<String>(path) else Result.failure(Exception("接收失败"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 客户端：连接组主并发送文件 */
    suspend fun sendAsClient(
        host: String,
        files: List<Pair<File, String>>,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val socket = Socket()
            socket.connect(InetSocketAddress(host, PORT), 8000)
            val out = socket.getOutputStream()
            P2pProtocol.sendFiles(out, files, onProgress)
            try { out.flush(); out.close() } catch (_: Exception) {}
            socket.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
