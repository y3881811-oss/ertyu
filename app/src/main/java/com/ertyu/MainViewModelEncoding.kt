package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.model.EncodingSaveHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

val ENCODINGS = listOf("UTF-8", "UTF-8 BOM", "UTF-16LE", "UTF-16BE", "GBK")

fun MainViewModel.openEncodingSave() {
    val s = _editor.value
    if (!s.isOpen) return
    EncodingSaveHolder.state.value = com.ertyu.model.EncodingSaveState(
        visible = true, content = s.content, sourceName = s.fileName
    )
}

fun MainViewModel.closeEncodingSave() {
    EncodingSaveHolder.state.value = com.ertyu.model.EncodingSaveState()
}

fun MainViewModel.saveAsEncoding(targetPath: String, encoding: String) {
    val st = EncodingSaveHolder.state.value
    if (targetPath.isBlank()) {
        showToast("请输入文件名")
        return
    }
    val file = if (targetPath.startsWith("/")) File(targetPath) else {
        val dir = leftPanel.value.currentUri?.path?.let(::File)
            ?: run { showToast("左面板目录不可用"); return }
        File(dir, targetPath)
    }
    if (file.exists()) {
        showToast("文件已存在：${file.name}")
        return
    }
    viewModelScope.launch {
        try {
            val charset = when (encoding) {
                "UTF-8 BOM" -> Charsets.UTF_8
                "UTF-16LE" -> Charsets.UTF_16LE
                "UTF-16BE" -> Charsets.UTF_16BE
                "GBK" -> java.nio.charset.Charset.forName("GBK")
                else -> Charsets.UTF_8
            }
            file.parentFile?.mkdirs()
            val bytes = st.content.toByteArray(charset)
            if (encoding == "UTF-8 BOM") {
                file.outputStream().use { out ->
                    out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    out.write(bytes)
                }
            } else {
                file.writeBytes(bytes)
            }
            AppLogger.i("EncodingSave", "另存为 $encoding：${file.name}")
            showToast("已另存为：$encoding · ${file.name}")
            EncodingSaveHolder.state.value = com.ertyu.model.EncodingSaveState()
            refresh(true)
        } catch (e: Exception) {
            showToast("另存失败：${e.message}")
        }
    }
}
