package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ChunkedTextFile
import com.ertyu.model.BigTextEditHolder
import com.ertyu.model.BigTextEditState
import com.ertyu.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 当前超大文本分页编辑会话（只在打开期间持有，不放进 StateFlow） */
object BigTextEditSession {
    @Volatile var chunk: ChunkedTextFile? = null
}

/** 打开超大文本的分页编辑器（>24MB 的本地文本） */
fun MainViewModel.openBigTextEditor(item: FileItem) {
    val file = File(item.path)
    if (!file.isFile) {
        showToast("文件不存在")
        return
    }
    BigTextEditSession.chunk = null
    BigTextEditHolder.state.value = BigTextEditState(
        visible = true,
        fileName = item.name,
        path = item.path,
        totalBytes = file.length(),
        loading = true,
        item = item
    )
    viewModelScope.launch {
        val chunk = withContext(Dispatchers.IO) {
            try {
                ChunkedTextFile(file).also { it.prepare() }
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Throwable) {
                null
            }
        }
        if (chunk == null) {
            BigTextEditHolder.state.update {
                it.copy(loading = false, error = "无法读取文件（内存不足或文件不可用）")
            }
            return@launch
        }
        BigTextEditSession.chunk = chunk
        BigTextEditHolder.state.update {
            it.copy(
                loading = false,
                pageCount = chunk.pageCount,
                charsetName = chunk.charsetName,
                pageIndex = 0,
                version = it.version + 1
            )
        }
        bigTextLoadPage(0)
    }
}

/** 提交当前页的文字改动到内存（页面切换、保存、退出前调用） */
fun MainViewModel.commitBigTextPage(text: String) {
    val chunk = BigTextEditSession.chunk ?: return
    val st = BigTextEditHolder.state.value
    if (st.pageIndex !in 0 until chunk.pageCount) return
    try {
        chunk.setPageText(st.pageIndex, text)
    } catch (_: Exception) {
    }
    BigTextEditHolder.state.update {
        it.copy(pageText = text, dirty = chunk.dirty, editedCount = chunk.editedCount)
    }
}

fun MainViewModel.bigTextLoadPage(index: Int) {
    val chunk = BigTextEditSession.chunk ?: return
    if (index < 0 || index >= chunk.pageCount) return
    BigTextEditHolder.state.update { it.copy(loading = true, error = null) }
    viewModelScope.launch {
        val text = withContext(Dispatchers.IO) {
            try {
                chunk.loadPageText(index)
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Throwable) {
                null
            }
        }
        if (text == null) {
            BigTextEditHolder.state.update {
                it.copy(loading = false, error = "读取第 ${index + 1} 页失败")
            }
        } else {
            BigTextEditHolder.state.update {
                it.copy(
                    loading = false,
                    pageIndex = index,
                    pageText = text,
                    version = it.version + 1
                )
            }
        }
    }
}

fun MainViewModel.bigTextSave(closeAfter: Boolean = false) {
    val chunk = BigTextEditSession.chunk ?: return
    val st = BigTextEditHolder.state.value
    if (st.saving) return
    if (!chunk.dirty) {
        if (closeAfter) closeBigTextEditor() else showToast("没有改动")
        return
    }
    BigTextEditHolder.state.update { it.copy(saving = true) }
    viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            try {
                chunk.save()
            } catch (_: Throwable) {
                false
            }
        }
        BigTextEditHolder.state.update {
            it.copy(
                saving = false,
                dirty = if (ok) false else chunk.dirty,
                editedCount = chunk.editedCount
            )
        }
        if (ok) {
            showToast("已保存")
            if (closeAfter) closeBigTextEditor()
        } else {
            showToast("保存失败")
        }
    }
}

fun MainViewModel.closeBigTextEditor() {
    BigTextEditSession.chunk = null
    BigTextEditHolder.state.value = BigTextEditState()
}
