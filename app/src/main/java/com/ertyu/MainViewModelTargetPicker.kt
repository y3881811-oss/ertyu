package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.model.FileItem
import com.ertyu.model.TargetPickerHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun MainViewModel.openTargetPicker(
    action: String,
    title: String,
    initialPath: String = ""
) {
    TargetPickerHolder.action = action
    TargetPickerHolder.state.value = com.ertyu.model.TargetPickerState(
        visible = true, title = title, initialPath = initialPath
    )
}

fun MainViewModel.closeTargetPicker() {
    TargetPickerHolder.state.value = com.ertyu.model.TargetPickerState()
}

fun MainViewModel.confirmTargetPicker(pathText: String) {
    val st = TargetPickerHolder.state.value
    if (!st.visible) return
    val path = pathText.trim()
    if (path.isBlank()) {
        TargetPickerHolder.state.update { it.copy(error = "路径不能为空") }
        return
    }
    val target = File(path)
    if (!target.isDirectory) {
        TargetPickerHolder.state.update { it.copy(error = "目标不是文件夹或不存在") }
        return
    }
    val action = TargetPickerHolder.action
    val targets = TargetPickerHolder.sourceUris
    closeTargetPicker()

    when (action) {
        "copy" -> copyItemsTo(targets, target, "复制")
        "move" -> copyItemsTo(targets, target, "移动", move = true)
        "extract" -> {
            val uris = targets // 复用同一批 sourceUris
            extractItemsTo(uris, target)
        }
    }
}

private fun MainViewModel.copyItemsTo(
    uris: List<String>,
    target: File,
    title: String,
    move: Boolean = false
) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
        val items = uris.mapNotNull { uriString ->
            try {
                val u = android.net.Uri.parse(uriString)
                val p = u.path
                if (p != null) File(p) else null
            } catch (_: Exception) { null }
        }
        if (items.isEmpty()) { showToast("没有可操作的文件"); return@launch }
        var ok = 0
        var fail = 0
        for (src in items) {
            val r = if (move) engine.move(android.net.Uri.fromFile(src), android.net.Uri.fromFile(target)) { }
            else engine.copy(android.net.Uri.fromFile(src), android.net.Uri.fromFile(target)) { }
            if (r) ok++ else fail++
        }
        showToast(if (fail == 0) "$title 完成 $ok 项" else "$title 完成：成功 $ok，失败 $fail")
        if (move) refresh(true)
        refresh(false)
        AppLogger.i("TargetPicker", "$title 到 ${target.absolutePath}：$ok 成功 $fail 失败")
    }
}

private fun MainViewModel.extractItemsTo(uris: List<String>, target: File) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
        var ok = 0
        var fail = 0
        for (u in uris) {
            val p = try { android.net.Uri.parse(u).path } catch (_: Exception) { null }
            val f = p?.let(::File)
            if (f == null || !f.isFile) { fail++; continue }
            val r = withContext(Dispatchers.IO) {
                com.ertyu.engine.ArchiveEngine.extract(f, target)
            }
            if (r.isSuccess) ok++ else fail++
        }
        showToast(if (fail == 0) "已解压 $ok 个压缩包" else "解压完成：成功 $ok，失败 $fail")
        AppLogger.i("TargetPicker", "解压到 ${target.absolutePath}：$ok 成功 $fail 失败")
    }
}
