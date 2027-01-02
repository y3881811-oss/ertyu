package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.TextCodec
import com.ertyu.model.FileItem
import com.ertyu.model.LargeTextEditorHolder
import com.ertyu.model.LargeTextEditorState
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.text.ContentIO
import io.github.rosemoe.sora.widget.CodeEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/** 超过 2MB 的本地文本用 sora-editor 打开（按行虚拟渲染，不再整段交给 Compose 文本控件）；超过此上限仍走只读预览 */
internal const val LARGE_TEXT_EDITOR_MAX = 24L * 1024 * 1024

/** 当前大文本编辑器会话（Content / 编辑器实例只在打开期间持有，不放进 StateFlow） */
object LargeTextEditorSession {
    @Volatile var content: Content? = null
    @Volatile var charset: Charset = StandardCharsets.UTF_8
    @Volatile var editor: CodeEditor? = null
}

fun MainViewModel.openLargeTextEditor(item: FileItem) {
    val file = File(item.path)
    val size = file.length()
    LargeTextEditorSession.editor?.let { ed ->
        try { ed.release() } catch (_: Exception) {}
    }
    LargeTextEditorSession.editor = null
    LargeTextEditorSession.content = null
    LargeTextEditorHolder.state.value = LargeTextEditorState(
        visible = true,
        fileName = item.name,
        path = item.path,
        sizeBytes = size,
        loading = true,
        item = item,
        fontSize = _editor.value.fontSize
    )
    viewModelScope.launch {
        val loaded = withContext(Dispatchers.IO) {
            try {
                val cs = TextCodec.detectCharset(file)
                // ContentIO 用 16KB 缓冲按行构建 Content，不产生整文件字符串副本
                val content = FileInputStream(file).use { input -> ContentIO.createFrom(input, cs) }
                Pair(content, cs)
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Throwable) {
                null
            }
        }
        if (loaded == null) {
            LargeTextEditorHolder.state.update {
                it.copy(loading = false, error = "无法读取文件（文件过大或内存不足）")
            }
        } else {
            LargeTextEditorSession.content = loaded.first
            LargeTextEditorSession.charset = loaded.second
            LargeTextEditorHolder.state.update {
                it.copy(
                    loading = false,
                    lineCount = loaded.first.lineCount,
                    charCount = loaded.first.length.toLong(),
                    charsetName = loaded.second.name(),
                    contentVersion = it.contentVersion + 1
                )
            }
        }
    }
}

fun MainViewModel.closeLargeTextEditor() {
    LargeTextEditorSession.content = null
    LargeTextEditorSession.editor?.let { ed ->
        try { ed.release() } catch (_: Exception) {}
    }
    LargeTextEditorSession.editor = null
    LargeTextEditorHolder.state.value = LargeTextEditorState()
}

/** 编辑器内容变化：更新脏标记、撤销/重做可用性、行列统计（不复制整段文本） */
fun MainViewModel.onLargeTextEditorContentChanged(editor: CodeEditor) {
    val content = editor.text
    LargeTextEditorHolder.state.update {
        it.copy(
            dirty = true,
            canUndo = editor.canUndo(),
            canRedo = editor.canRedo(),
            lineCount = editor.lineCount,
            charCount = content.length.toLong()
        )
    }
}

fun MainViewModel.updateLargeTextEditorCursor(line: Int, column: Int) {
    LargeTextEditorHolder.state.update {
        it.copy(cursorLine = line, cursorColumn = column)
    }
}

fun MainViewModel.largeTextEditorUndo() {
    val ed = LargeTextEditorSession.editor ?: return
    try {
        ed.undo()
    } catch (_: Exception) {
        return
    }
    onLargeTextEditorContentChanged(ed)
}

fun MainViewModel.largeTextEditorRedo() {
    val ed = LargeTextEditorSession.editor ?: return
    try {
        ed.redo()
    } catch (_: Exception) {
        return
    }
    onLargeTextEditorContentChanged(ed)
}

fun MainViewModel.increaseLargeTextEditorFont() {
    LargeTextEditorHolder.state.update {
        it.copy(fontSize = (it.fontSize + 2f).coerceAtMost(32f))
    }
}

fun MainViewModel.decreaseLargeTextEditorFont() {
    LargeTextEditorHolder.state.update {
        it.copy(fontSize = (it.fontSize - 2f).coerceAtLeast(10f))
    }
}

/** 保存大文本文件：直接 Content → 文件流写回（ContentIO.writeTo），不拼整文件字符串 */
fun MainViewModel.saveLargeTextEditor(closeAfter: Boolean = false) {
    val st = LargeTextEditorHolder.state.value
    val ed = LargeTextEditorSession.editor ?: return
    if (st.saving || st.path.isBlank()) return
    val file = File(st.path)
    LargeTextEditorHolder.state.update { it.copy(saving = true) }
    try { ed.setEditable(false) } catch (_: Exception) {}
    viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            var tmp: File? = null
            try {
                tmp = File(file.parentFile, ".${file.name}.satmp")
                FileOutputStream(tmp).use { out ->
                    ContentIO.writeTo(ed.text, out, LargeTextEditorSession.charset, false)
                }
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
                true
            } catch (_: OutOfMemoryError) {
                try { tmp?.delete() } catch (_: Exception) {}
                false
            } catch (_: Throwable) {
                try { tmp?.delete() } catch (_: Exception) {}
                false
            }
        }
        try { ed.setEditable(true) } catch (_: Exception) {}
        LargeTextEditorHolder.state.update {
            it.copy(saving = false, dirty = if (ok) false else it.dirty)
        }
        if (ok) {
            showToast("已保存")
            if (closeAfter) closeLargeTextEditor()
        } else {
            showToast("保存失败")
        }
    }
}
