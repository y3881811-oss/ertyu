package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.HexEditorEngine
import com.ertyu.model.HexEditHolder
import com.ertyu.model.HexEditState
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private var hexBytes = ByteArray(0)

fun MainViewModel.openHexEditor(item: FileItem) {
    val f = File(item.path)
    HexEditHolder.state.value = HexEditState(visible = true, path = f.absolutePath, name = item.name, loading = true)
    viewModelScope.launch {
        val r = HexEditorEngine.read(f)
        r.onSuccess { bytes ->
            hexBytes = bytes
            HexEditHolder.state.update {
                it.copy(lines = HexEditorEngine.format(bytes), loading = false, dirty = false)
            }
        }.onFailure {
            HexEditHolder.state.update { it.copy(loading = false) }
            showToast("打开失败：${it.message}")
        }
    }
}

fun MainViewModel.closeHexEditor() {
    hexBytes = ByteArray(0)
    HexEditHolder.state.value = HexEditState()
}

fun MainViewModel.editHexByte(lineIndex: Int, hexPart: String) {
    val st = HexEditHolder.state.value
    val base = lineIndex * 16
    val parsed = HexEditorEngine.parse(hexPart, base, hexBytes) ?: return
    hexBytes[parsed.first] = parsed.second
    HexEditHolder.state.update {
        it.copy(lines = HexEditorEngine.format(hexBytes), dirty = true)
    }
}

fun MainViewModel.saveHexEditor() {
    val st = HexEditHolder.state.value
    if (!st.dirty) return
    viewModelScope.launch {
        val r = HexEditorEngine.save(File(st.path), hexBytes)
        r.onSuccess {
            AppLogger.i("HexEdit", "已保存 ${st.name}")
            HexEditHolder.state.update { it.copy(dirty = false) }
            showToast("已保存")
        }.onFailure { showToast("保存失败：${it.message}") }
    }
}
