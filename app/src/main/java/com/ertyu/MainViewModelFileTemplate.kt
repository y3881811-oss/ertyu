package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.FileTemplateStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.nio.charset.StandardCharsets

data class FileTemplateState(
    val visible: Boolean = false,
    val isLeft: Boolean = true,
    val selected: Int = 0,
    val fileName: String = ""
)

object FileTemplateHolder {
    val state = MutableStateFlow(FileTemplateState())
}

fun MainViewModel.openFileTemplate(isLeft: Boolean) {
    val first = FileTemplateStore.templates.firstOrNull()
    FileTemplateHolder.state.value = FileTemplateState(
        visible = true, isLeft = isLeft, selected = 0,
        fileName = first?.fileName ?: ""
    )
}

fun MainViewModel.closeFileTemplate() {
    FileTemplateHolder.state.value = FileTemplateState()
}

fun MainViewModel.selectFileTemplate(index: Int) {
    val st = FileTemplateHolder.state.value
    FileTemplateHolder.state.value = st.copy(
        selected = index,
        fileName = FileTemplateStore.templates.getOrNull(index)?.fileName ?: st.fileName
    )
}

fun MainViewModel.updateFileTemplateName(name: String) {
    FileTemplateHolder.state.value = FileTemplateHolder.state.value.copy(fileName = name)
}

/** 用模板新建文件：写入模板初始内容 */
fun MainViewModel.createFileFromTemplate() {
    val st = FileTemplateHolder.state.value
    val name = st.fileName.trim()
    if (name.isEmpty()) { showToast("请输入文件名"); return }
    val dir = flowOf(st.isLeft).value.currentUri?.path?.let(::File) ?: run {
        showToast("面板目录不可用"); return
    }
    val tpl = FileTemplateStore.templates.getOrNull(st.selected)
    viewModelScope.launch {
        try {
            val f = File(dir, name)
            if (f.exists()) { showToast("文件已存在"); return@launch }
            f.parentFile?.mkdirs()
            f.writeText(tpl?.content ?: "", StandardCharsets.UTF_8)
            showToast("已创建：${f.name}")
            closeFileTemplate()
            refresh(st.isLeft)
        } catch (e: Exception) {
            showToast("创建失败：${e.message}")
        }
    }
}
