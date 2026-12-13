package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class PeerDevice(
    val name: String,
    val address: String,
    val isBluetooth: Boolean
)

data class P2pTransferState(
    val visible: Boolean = false,
    val mode: Int = 0,              // 0 蓝牙，1 WiFi Direct
    val scanning: Boolean = false,
    val devices: List<PeerDevice> = emptyList(),
    val connected: Boolean = false,
    val peer: PeerDevice? = null,
    val sending: Boolean = false,
    val receiving: Boolean = false,
    val busyText: String = "",
    val progress: Int = 0,          // 0..100
    val error: String? = null,
    val selectedPaths: List<String> = emptyList(),
    val receivedCount: Int = 0
)

object P2pTransferHolder {
    val state = MutableStateFlow(P2pTransferState())
}
