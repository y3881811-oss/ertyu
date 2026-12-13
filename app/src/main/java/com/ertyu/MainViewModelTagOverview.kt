package com.ertyu

import com.ertyu.engine.TagOverview
import com.ertyu.model.FileItem
import com.ertyu.model.TagOverviewHolder
import kotlinx.coroutines.flow.update
import java.io.File

fun MainViewModel.openTagOverview() {
    TagOverviewHolder.state.value = com.ertyu.model.TagOverviewState(
        visible = true,
        notes = TagOverview.notes(),
        colors = TagOverview.colors(),
        trash = TagOverview.trash()
    )
}

fun MainViewModel.closeTagOverview() {
    TagOverviewHolder.state.value = com.ertyu.model.TagOverviewState()
}

fun MainViewModel.updateTagOverviewNoteSearch(q: String) {
    TagOverviewHolder.state.update { it.copy(noteSearch = q) }
}

fun MainViewModel.openTaggedFile(path: String) {
    closeTagOverview()
    val f = File(path)
    if (!f.exists()) { showToast("文件已不存在"); return }
    val item = FileItem(f.name, android.net.Uri.fromFile(f).toString(),
        android.net.Uri.fromFile(f), f.isDirectory, f.absolutePath)
    if (f.isDirectory) openDirectory(true, item.uri) else openFile(item)
}

fun MainViewModel.deleteNoteFromOverview(path: String) {
    com.ertyu.engine.NoteStore.delete(path)
    TagOverviewHolder.state.update { it.copy(notes = TagOverview.notes()) }
    showToast("备注已删除")
}

fun MainViewModel.removeColorFromOverview(path: String) {
    com.ertyu.engine.ColorLabelStore.set(path, null)
    TagOverviewHolder.state.update { it.copy(colors = TagOverview.colors()) }
    showToast("颜色标签已移除")
}
