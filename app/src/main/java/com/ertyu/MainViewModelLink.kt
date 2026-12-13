package com.ertyu

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.LinkEngine
import com.ertyu.model.FileItem
import com.ertyu.model.LinkHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openLinkDialog(item: FileItem) {
    LinkHolder.state.value = com.ertyu.model.LinkState(
        visible = true,
        sourcePath = item.path,
        sourceName = item.name,
        name = item.name
    )
}

fun MainViewModel.closeLinkDialog() {
    LinkHolder.state.value = com.ertyu.model.LinkState()
}

private fun MainViewModel.createLink(symlink: Boolean) {
    val st = LinkHolder.state.value
    val dir = leftPanel.value.currentUri?.path?.let(::File)
    if (dir == null) {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        val source = File(st.sourcePath)
        val r = if (symlink) LinkEngine.createSymlink(source, dir, st.name)
        else LinkEngine.createHardLink(source, dir, st.name)
        when (r) {
            is LinkEngine.Result.Success -> {
                showToast(if (symlink) "软链接已创建" else "硬链接已创建")
                LinkHolder.state.value = com.ertyu.model.LinkState()
                refresh(true)
            }
            is LinkEngine.Result.Failure -> showToast(r.message)
        }
    }
}

fun MainViewModel.createHardLink() = createLink(false)
fun MainViewModel.createSymlink() = createLink(true)
