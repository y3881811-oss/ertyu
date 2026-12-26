package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.model.BatchNewFileHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** 批量新建文件：每行一个文件名，忽略空行、去重，已存在的跳过。 */
fun MainViewModel.openBatchNewFile(isLeft: Boolean) {
    BatchNewFileHolder.state.value = com.ertyu.model.BatchNewFileState(visible = true, isLeft = isLeft)
}

fun MainViewModel.closeBatchNewFile() {
    BatchNewFileHolder.state.update { it.copy(visible = false, creating = false) }
}

fun MainViewModel.createBatchFiles(names: List<String>) {
    val snap = BatchNewFileHolder.state.value
    if (snap.creating) return
    val parent = flowOf(snap.isLeft).value.currentUri?.path?.let(::File)
    if (parent == null || !parent.isDirectory) {
        showToast("当前目录还没就绪，请稍后再试")
        return
    }
    val cleaned = names
        .map { it.trim().replace("/", "_").replace("\\", "_") }
        .filter { it.isNotEmpty() }
        .distinct()
    if (cleaned.isEmpty()) { showToast("没有有效的文件名"); return }

    BatchNewFileHolder.state.update { it.copy(creating = true) }
    viewModelScope.launch {
        var ok = 0
        var skip = 0
        var fail = 0
        for (name in cleaned) {
            val f = File(parent, name)
            if (f.exists()) { skip++; continue }
            try {
                f.parentFile?.mkdirs()
                if (f.createNewFile()) ok++ else fail++
            } catch (e: Exception) {
                AppLogger.e("BatchNewFile", "创建失败 $name", e)
                fail++
            }
        }
        BatchNewFileHolder.state.update { it.copy(visible = false, creating = false) }
        showToast("创建完成：成功 $ok，跳过 $skip，失败 $fail")
        refresh(snap.isLeft)
    }
}
