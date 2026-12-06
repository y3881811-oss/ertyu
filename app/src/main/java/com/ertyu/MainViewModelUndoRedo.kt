package com.ertyu

import com.ertyu.model.UndoRedoHolder
import kotlinx.coroutines.flow.update

/** 编辑器撤销/重做栈：整段文本快照，上限 80 步，300ms 内连续输入合并 */
private val undoStack = ArrayDeque<String>()
private val redoStack = ArrayDeque<String>()
private var lastText = ""
private var lastEditMs = 0L

fun MainViewModel.recordEditorEdit(text: String) {
    if (text == lastText) return
    val now = System.currentTimeMillis()
    val merge = now - lastEditMs < 300 && undoStack.isNotEmpty()
    if (!merge) {
        undoStack.addLast(lastText)
        if (undoStack.size > 80) undoStack.removeFirst()
    }
    redoStack.clear()
    lastText = text
    lastEditMs = now
    publish()
}

fun MainViewModel.undoEditor(onText: (String) -> Unit) {
    if (undoStack.isEmpty()) return
    redoStack.addLast(lastText)
    val prev = undoStack.removeLast()
    lastText = prev
    lastEditMs = 0L
    _editor.update { it.copy(content = prev) }
    onText(prev)
    publish()
}

fun MainViewModel.redoEditor(onText: (String) -> Unit) {
    if (redoStack.isEmpty()) return
    undoStack.addLast(lastText)
    val next = redoStack.removeLast()
    lastText = next
    lastEditMs = 0L
    _editor.update { it.copy(content = next) }
    onText(next)
    publish()
}

fun MainViewModel.resetUndoRedo(initialText: String) {
    undoStack.clear()
    redoStack.clear()
    lastText = initialText
    lastEditMs = 0L
    publish()
}

private fun publish() {
    UndoRedoHolder.state.update {
        it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
    }
}
