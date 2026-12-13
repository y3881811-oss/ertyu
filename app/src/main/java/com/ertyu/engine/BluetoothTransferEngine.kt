@file:Suppress("MissingPermission")
package com.ertyu.engine

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import com.ertyu.model.PeerDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** 蓝牙 RFCOMM 点对点传输引擎（独立新文件），协议见 P2pProtocol。 */
object BluetoothTransferEngine {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun adapter(context: Context): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun pairedDevices(context: Context): List<PeerDevice> = try {
        adapter(context)?.bondedDevices?.map {
            PeerDevice(it.name ?: it.address, it.address, true)
        } ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun send(
        context: Context,
        address: String,
        files: List<Pair<File, String>>,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val a = adapter(context) ?: return@withContext Result.failure(Exception("本机不支持蓝牙"))
            a.cancelDiscovery()
            val device: BluetoothDevice = a.getRemoteDevice(address)
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            val out = socket.getOutputStream()
            P2pProtocol.sendFiles(out, files, onProgress)
            try { out.flush(); out.close() } catch (_: Exception) {}
            socket.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 接收一个连接里的一个文件；返回保存路径 */
    suspend fun acceptOnce(
        context: Context,
        saveDir: File,
        onProgress: (done: Long, total: Long, name: String) -> Unit = { _, _, _ -> }
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val a = adapter(context) ?: return@withContext Result.failure(Exception("本机不支持蓝牙"))
            val server = a.listenUsingRfcommWithServiceRecord("EyuP2P", SPP_UUID)
            val socket = server.accept() ?: return@withContext Result.failure(Exception("没有设备连入"))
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
}
