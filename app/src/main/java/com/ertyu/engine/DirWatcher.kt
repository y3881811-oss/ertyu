package com.ertyu.engine

import androidx.lifecycle.viewModelScope
import com.ertyu.MainViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** 目录自动刷新：轮询目录签名（子项数 + 最大修改时间），变化则刷新面板 */
object DirWatcher {
    val enabled = MutableStateFlow(false)
    private var job: Job? = null

    fun start(vm: MainViewModel) {
        if (job?.isActive == true) return
        job = vm.viewModelScope.launch {
            while (isActive && enabled.value) {
                delay(3000)
                if (!enabled.value) continue
                listOf(true, false).forEach { left ->
                    val path = vm.flowOf(left).value.currentUri?.path ?: return@forEach
                    val dir = File(path)
                    if (!dir.isDirectory) return@forEach
                    val sig = try {
                        val kids = dir.listFiles() ?: return@forEach
                        kids.size.toLong() * 1_000_000 + (kids.maxOfOrNull { it.lastModified() } ?: 0L) % 1_000_000
                    } catch (_: Exception) { return@forEach }
                    val key = if (left) "L" else "R"
                    if (lastSig[key] != sig) {
                        lastSig[key] = sig
                        if (initialized[key] == true) {
                            vm.refreshQuiet(left)
                        } else {
                            initialized[key] = true
                        }
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        lastSig.clear()
        initialized.clear()
    }

    private val lastSig = HashMap<String, Long>()
    private val initialized = HashMap<String, Boolean>()
}
