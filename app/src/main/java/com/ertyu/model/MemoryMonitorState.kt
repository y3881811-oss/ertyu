package com.ertyu.model

import com.ertyu.engine.MemorySnapshot
import kotlinx.coroutines.flow.MutableStateFlow

data class MemoryMonitorState(
    val visible: Boolean = false,
    val snapshot: MemorySnapshot = MemorySnapshot()
)

object MemoryMonitorHolder {
    val state = MutableStateFlow(MemoryMonitorState())
}
