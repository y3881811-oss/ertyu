package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.FolderTemplateStore
import com.ertyu.model.FolderTemplateHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openFolderTemplate(isLeft: Boolean) {
    FolderTemplateHolder.state.value = com.ertyu.model.FolderTemplateState(visible = true, isLeft = isLeft)
    if (FolderTemplateStore.templates.value.isEmpty()) {
        FolderTemplateStore.save(FolderTemplateStore.defaultTemplates())
    }
}

fun MainViewModel.closeFolderTemplate() {
    FolderTemplateHolder.state.value = com.ertyu.model.FolderTemplateState()
}

fun MainViewModel.selectFolderTemplate(index: Int) {
    FolderTemplateHolder.state.update { it.copy(selectedTemplate = index) }
}

fun MainViewModel.createFromTemplate(name: String) {
    val st = FolderTemplateHolder.state.value
    if (name.isBlank()) {
        showToast("请输入文件夹名称")
        return
    }
    val tpl = FolderTemplateStore.templates.value.getOrNull(st.selectedTemplate)
    if (tpl == null) {
        showToast("请选择一个模板")
        return
    }
    val parent = flowOf(st.isLeft).value.currentUri?.path?.let(::File)
    if (parent == null) {
        showToast("当前目录不可用")
        return
    }
    viewModelScope.launch {
        val root = File(parent, name.trim())
        if (root.exists()) {
            showToast("文件夹已存在")
            return@launch
        }
        root.mkdirs()
        tpl.children.forEach { File(root, it).mkdirs() }
        showToast("已按「${tpl.name}」创建 ${tpl.children.size + 1} 个文件夹")
        FolderTemplateHolder.state.value = com.ertyu.model.FolderTemplateState()
        refresh(st.isLeft)
    }
}
