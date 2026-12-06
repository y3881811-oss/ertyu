package com.ertyu

import com.ertyu.model.EditorTab
import com.ertyu.model.EditorTabsHolder
import kotlinx.coroutines.flow.update

/** 把当前编辑器内容同步进标签列表（按 uri 去重） */
fun MainViewModel.syncEditorTab() {
    val s = _editor.value
    val uri = s.uri?.toString() ?: return
    val tab = EditorTab(uri, s.fileName, s.content, s.originalContent)
    EditorTabsHolder.tabs.update { list ->
        val idx = list.indexOfFirst { it.uriString == uri }
        if (idx >= 0) list.toMutableList().also { it[idx] = tab } else list + tab
    }
    val idx = EditorTabsHolder.tabs.value.indexOfFirst { it.uriString == uri }
    if (idx >= 0) EditorTabsHolder.activeIndex.value = idx
}

private fun MainViewModel.loadTab(index: Int) {
    val tabs = EditorTabsHolder.tabs.value
    if (index !in tabs.indices) return
    val t = tabs[index]
    EditorTabsHolder.activeIndex.value = index
    _editor.update {
        it.copy(
            uri = android.net.Uri.parse(t.uriString),
            fileName = t.fileName,
            content = t.content,
            originalContent = t.originalContent,
            isLoading = false,
            error = null,
            findVisible = false,
            jumpDialogVisible = false
        )
    }
    resetUndoRedo(t.content)
}

fun MainViewModel.switchEditorTab(index: Int) {
    syncEditorTab()
    loadTab(index)
}

fun MainViewModel.closeEditorTab(index: Int) {
    val list = EditorTabsHolder.tabs.value.toMutableList()
    if (index !in list.indices) return
    list.removeAt(index)
    EditorTabsHolder.tabs.value = list
    if (list.isEmpty()) {
        closeEditor()
        return
    }
    val target = index.coerceAtMost(list.lastIndex)
    loadTab(target)
}
