package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ExifEditor
import com.ertyu.model.ExifHolder
import com.ertyu.model.ExifState
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openExif(item: FileItem) {
    val f = File(item.path)
    ExifHolder.state.value = ExifState(visible = true, path = f.absolutePath, name = f.name, busy = true)
    viewModelScope.launch {
        val r = ExifEditor.read(f)
        r.onSuccess { info ->
            ExifHolder.state.update { it.copy(info = info, busy = false) }
        }.onFailure {
            ExifHolder.state.update { it.copy(busy = false) }
            AppLogger.e("Exif", "读取失败 ${item.name}", it)
            showToast("读取 EXIF 失败：${it.message}")
        }
    }
}

fun MainViewModel.closeExif() {
    ExifHolder.state.value = ExifState()
}

fun MainViewModel.saveExif(description: String, artist: String, dateTime: String) {
    val st = ExifHolder.state.value
    if (st.path.isBlank()) return
    viewModelScope.launch {
        ExifHolder.state.update { it.copy(busy = true) }
        val r = ExifEditor.write(File(st.path), description, artist, dateTime)
        ExifHolder.state.update { it.copy(busy = false) }
        r.onSuccess {
            showToast("EXIF 已保存")
            ExifHolder.state.value = ExifState()
        }.onFailure { showToast("保存失败：${it.message}") }
    }
}
