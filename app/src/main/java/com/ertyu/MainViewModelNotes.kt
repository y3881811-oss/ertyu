package com.ertyu

import com.ertyu.engine.NoteStore
import com.ertyu.model.FileItem
import com.ertyu.model.NoteHolder
import kotlinx.coroutines.flow.update

fun MainViewModel.openNote(item: FileItem) {
    NoteHolder.state.value = com.ertyu.model.NoteState(
        visible = true,
        path = item.path,
        name = item.name,
        text = NoteStore.get(item.path) ?: ""
    )
}

fun MainViewModel.closeNote() {
    NoteHolder.state.value = com.ertyu.model.NoteState()
}

fun MainViewModel.saveNote(text: String) {
    val st = NoteHolder.state.value
    if (st.path.isBlank()) return
    NoteStore.set(st.path, text)
    showToast(if (text.isBlank()) "备注已删除" else "备注已保存")
    NoteHolder.state.value = com.ertyu.model.NoteState()
}
