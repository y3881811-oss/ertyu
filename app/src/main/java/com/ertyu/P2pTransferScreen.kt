@file:Suppress("MissingPermission")
package com.ertyu

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ertyu.engine.WifiDirectTransferEngine
import com.ertyu.model.P2pTransferHolder
import com.ertyu.model.PeerDevice
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 点对点传输界面（独立新文件），蓝牙 + WiFi Direct */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun P2pTransferScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val state by P2pTransferHolder.state.collectAsState()
    val scope = rememberCoroutineScope()

    val permissions = remember {
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list += Manifest.permission.BLUETOOTH_SCAN
            list += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list += Manifest.permission.NEARBY_DEVICES
        }
        list.toTypedArray()
    }
    val requestPerms = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    // WiFi Direct 设备列表广播
    val wifiChannel = remember { WifiDirectTransferEngine.channel(context) }
    LaunchedEffect(state.mode, state.visible) {
        if (state.mode != 1 || !state.visible) return@LaunchedEffect
        requestPerms.launch(permissions)
        wifiChannel?.let { ch ->
            WifiDirectTransferEngine.discover(context, ch) { ok ->
                if (!ok) P2pTransferHolder.state.update {
                    it.copy(error = "搜索失败，请确认已开启 WiFi Direct")
                }
            }
        }
    }
    DisposableEffect(state.mode, state.visible) {
        if (state.mode != 1 || !state.visible) return@DisposableEffect onDispose { }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION == intent.action) {
                    val list: WifiP2pDeviceList? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_P2P_DEVICE_LIST, WifiP2pDeviceList::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_P2P_DEVICE_LIST)
                    }
                    val devices = list?.deviceList?.map { d: WifiP2pDevice ->
                        PeerDevice(d.deviceName, d.deviceAddress, false)
                    } ?: emptyList()
                    vm.onWifiPeers(devices)
                }
            }
        }
        context.registerReceiver(receiver, IntentFilter(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION))
        onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) {} }
    }

    BackHandler { vm.closeP2p() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("点对点传文件") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeP2p() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            TabRow(selectedTabIndex = state.mode) {
                Tab(selected = state.mode == 0, onClick = { vm.setP2pMode(0) }) { Text("蓝牙", Modifier.padding(12.dp)) }
                Tab(selected = state.mode == 1, onClick = { vm.setP2pMode(1) }) { Text("WiFi Direct", Modifier.padding(12.dp)) }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "发送：先在主面板选中文件再进入；接收保存到 Download/EyuReceive。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { requestPerms.launch(permissions) }) { Text("授权") }
                if (state.mode == 0) {
                    OutlinedButton(onClick = { vm.refreshBluetoothDevices(context) }) { Text("刷新蓝牙设备") }
                }
                OutlinedButton(onClick = { vm.bluetoothReceive(context) }, enabled = !state.receiving) {
                    Text(if (state.receiving) "等待中…" else "蓝牙接收")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    wifiChannel?.let { ch -> WifiDirectTransferEngine.discover(context, ch) { } }
                }) { Text("搜索 WiFi 设备") }
            }

            if (state.busyText.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(state.busyText, style = MaterialTheme.typography.bodySmall)
            }
            state.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (state.receivedCount > 0) {
                Spacer(Modifier.height(4.dp))
                Text("本次已接收 ${state.receivedCount} 个文件", style = MaterialTheme.typography.labelSmall)
            }

            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(state.devices, key = { it.address }) { device ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            scope.launch {
                                if (device.isBluetooth) vm.bluetoothSend(context, device)
                                else vm.wifiDirectConnect(context, device)
                            }
                        }.padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (device.isBluetooth) Icons.Default.PhoneAndroid
                            else Icons.Default.Wifi,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(device.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            Text(device.address, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (device.isBluetooth) "发送" else "连接", color = MaterialTheme.colorScheme.primary)
                    }
                    HorizontalDivider()
                }
            }
            if (state.devices.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有发现设备", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
