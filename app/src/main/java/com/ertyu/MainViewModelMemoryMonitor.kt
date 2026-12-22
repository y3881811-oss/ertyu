package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.MemoryMonitorEngine
import com.ertyu.model.MemoryMonitorHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 实时内存占用：每 2 秒采样一次 */
fun MainViewModel.openMemoryMonitor() {
    if (MemoryMonitorHolder.state.value.visible) return
    MemoryMonitorHolder.state.update { it.copy(visible = true) }
    viewModelScope.launch {
        while (isActive && MemoryMonitorHolder.state.value.visible) {
            val snap = MemoryMonitorEngine.sample(getApplication())
            MemoryMonitorHolder.state.update { it.copy(snapshot = snap) }
            delay(2000L)
        }
    }
}

fun MainViewModel.closeMemoryMonitor() {
    MemoryMonitorHolder.state.update { it.copy(visible = false) }
}
