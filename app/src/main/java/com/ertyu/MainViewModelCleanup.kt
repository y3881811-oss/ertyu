package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.EmptyCleaner
import com.ertyu.engine.RenameHistoryStore
import com.ertyu.engine.RenameRecord
import com.ertyu.model.EmptyCleanHolder
import com.ertyu.model.RenameHistoryHolder
import com.ertyu.model.TopFoldersHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun MainViewModel.openEmptyClean() {
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    EmptyCleanHolder.state.value = com.ertyu.model.EmptyCleanState(visible = true, scanning = true)
    viewModelScope.launch {
        val targets = EmptyCleaner.scan(dir)
        EmptyCleanHolder.state.update { it.copy(targets = targets, scanning = false) }
        showToast("扫描到 ${targets.size} 个空文件/空目录")
    }
}

fun MainViewModel.closeEmptyClean() {
    EmptyCleanHolder.state.value = com.ertyu.model.EmptyCleanState()
}

fun MainViewModel.toggleEmptyTarget(path: String) {
    EmptyCleanHolder.state.update {
        val set = it.selected.toMutableSet()
        if (!set.add(path)) set.remove(path)
        it.copy(selected = set)
    }
}

fun MainViewModel.deleteEmptyTargets() {
    val st = EmptyCleanHolder.state.value
    if (st.selected.isEmpty()) {
        showToast("请先选择要清理的项目")
        return
    }
    viewModelScope.launch {
        var ok = 0
        var fail = 0
        withContext(Dispatchers.IO) {
            st.targets.filter { it.path in st.selected }.forEach { t ->
                val f = File(t.path)
                try {
                    if (t.isDirectory) {
                        if (f.listFiles()?.isEmpty() == true && f.delete()) ok++ else fail++
                    } else {
                        if (f.exists() && f.length() == 0L && f.delete()) ok++ else fail++
                    }
                } catch (_: Exception) {
                    fail++
                }
            }
        }
        EmptyCleanHolder.state.update { it.copy(done = true, selected = emptySet()) }
        AppLogger.i("EmptyClean", "清理 $ok 项，失败 $fail")
        showToast(if (fail == 0) "已清理 $ok 项" else "清理 $ok 项，失败 $fail")
        refresh(true)
    }
}

fun MainViewModel.openRenameHistory() {
    RenameHistoryHolder.state.value = com.ertyu.model.RenameHistoryState(visible = true)
}

fun MainViewModel.closeRenameHistory() {
    RenameHistoryHolder.state.value = com.ertyu.model.RenameHistoryState()
}

fun MainViewModel.undoRenameBatch(index: Int) {
    val batch = RenameHistoryStore.batches.value.getOrNull(index) ?: return
    RenameHistoryHolder.state.update { it.copy(busy = true) }
    viewModelScope.launch {
        val (ok, fail) = withContext(Dispatchers.IO) { RenameHistoryStore.undo(batch) }
        RenameHistoryHolder.state.update { it.copy(busy = false) }
        showToast(if (fail == 0) "已撤销 $ok 项重命名" else "撤销 $ok 项，失败 $fail")
        refresh(true)
        refresh(false)
    }
}

fun MainViewModel.openTopFolders() {
    val dir = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    TopFoldersHolder.state.value = com.ertyu.model.TopFoldersState(visible = true, title = dir.name, busy = true)
    viewModelScope.launch {
        val list = withContext(Dispatchers.IO) {
            val out = ArrayList<Pair<String, Long>>()
            dir.listFiles()?.filter { it.isDirectory }?.forEach { d ->
                val size = com.ertyu.engine.ItemSizeEngine.calculate(d).bytes
                out.add(d.name to size)
            }
            out.sortedByDescending { it.second }.take(20)
        }
        TopFoldersHolder.state.update { it.copy(items = list, busy = false) }
    }
}

fun MainViewModel.closeTopFolders() {
    TopFoldersHolder.state.value = com.ertyu.model.TopFoldersState()
}
