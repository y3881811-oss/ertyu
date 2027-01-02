package com.ertyu

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.FileOpItem
import com.ertyu.engine.FileOpRecord
import com.ertyu.engine.FileOpType
import com.ertyu.engine.OperationHistory
import com.ertyu.engine.RecycleBinManager
import com.ertyu.engine.RemoteFileEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 打开 / 关闭操作历史页面 */
fun MainViewModel.openOperationHistory() {
    com.ertyu.model.OperationHistoryHolder.visible.value = true
}

fun MainViewModel.closeOperationHistory() {
    com.ertyu.model.OperationHistoryHolder.visible.value = false
}

fun MainViewModel.clearOperationHistory() {
    OperationHistory.clear()
    showToast("已清空操作历史")
}

/** 撤销最近一条仍可撤销的操作 */
fun MainViewModel.undoLastFileOp() {
    val record = OperationHistory.records.value.firstOrNull { it.undoable }
    if (record == null) {
        showToast("没有可撤销的操作")
        return
    }
    undoFileOp(record)
}

/** 撤销指定记录 */
fun MainViewModel.undoFileOp(record: FileOpRecord) {
    if (!record.undoable) {
        showToast("这项操作无法撤销")
        return
    }
    viewModelScope.launch {
        showToast("正在撤销：${record.title}")
        val err = withContext(Dispatchers.IO) { performUndo(record) }
        OperationHistory.remove(record.id)
        showToast(err ?: "已撤销：${record.title}")
        refresh(true)
        refresh(false)
    }
}

/** 返回 null 表示撤销成功，否则返回失败原因 */
private suspend fun MainViewModel.performUndo(record: FileOpRecord): String? {
    val app = getApplication<Application>()
    return when (record.type) {
        FileOpType.COPY -> {
            val ok = record.items.all { item ->
                item.toUri.isNotBlank() && engine.delete(Uri.parse(item.toUri))
            }
            if (ok) null else "部分副本已不存在，未能完全撤销"
        }
        FileOpType.MOVE -> {
            val ok = record.items.all { item ->
                val src = Uri.parse(item.toUri)
                val parent = parentDirUriOf(item.fromUri)
                if (parent == null) false else engine.move(src, parent)
            }
            if (ok) null else "原位置不可用或文件已被修改，无法移回"
        }
        FileOpType.RENAME -> {
            val ok = record.items.all { item ->
                val oldName = Uri.parse(item.fromUri).lastPathSegment?.substringAfterLast('/')
                    ?: item.fromUri.substringAfterLast('/')
                if (oldName.isBlank()) false else engine.rename(Uri.parse(item.toUri), oldName) != null
            }
            if (ok) null else "文件可能已被修改或删除，无法改回原名"
        }
        FileOpType.DELETE -> {
            val trashItems = RecycleBinManager.getItems(app)
            var missing = false
            record.items.forEach { item ->
                val t = if (item.trashId.isNotBlank()) {
                    trashItems.firstOrNull { it.id == item.trashId }
                } else {
                    val originalPath = Uri.parse(item.fromUri).path
                    trashItems.firstOrNull { it.originalPath == originalPath }
                }
                if (t == null || !RecycleBinManager.restore(app, t)) missing = true
            }
            if (missing) "回收站里已找不到部分文件（可能已被清空），无法恢复" else null
        }
    }
}

/** 给「复制/移动」生成目标里该项的 Uri；content:// 等不支持的 scheme 返回 null（不记录撤销） */
internal fun childFileUri(dirUri: Uri, name: String): Uri? = when {
    RemoteFileEngine.isRemote(dirUri) -> {
        val base = (dirUri.path ?: "/").trimEnd('/')
        val path = if (base.isEmpty()) "/$name" else "$base/$name"
        RemoteFileEngine.uriOf(dirUri.host ?: "", path)
    }
    dirUri.scheme == "file" -> Uri.fromFile(File(dirUri.path ?: return null, name))
    else -> null
}

/** 由文件 Uri 得到所在目录 Uri */
private fun parentDirUriOf(uriString: String): Uri? {
    val u = Uri.parse(uriString)
    return when {
        RemoteFileEngine.isRemote(u) -> {
            val p = (u.path ?: "/").trimEnd('/')
            val parent = if (p.isEmpty()) "/" else p.substringBeforeLast('/', "").ifBlank { "/" }
            RemoteFileEngine.uriOf(u.host ?: "", parent)
        }
        u.scheme == "file" -> u.path?.let(::File)?.parentFile?.let { Uri.fromFile(it) }
        else -> null
    }
}

/** 记录一次「复制/移动」操作（供撤销用） */
internal fun MainViewModel.recordTransfer(
    type: FileOpType,
    title: String,
    sourceItems: List<FileOpItem>
) {
    if (sourceItems.isEmpty()) return
    OperationHistory.add(
        FileOpRecord(
            type = type,
            title = title,
            items = sourceItems,
            undoable = sourceItems.all { it.toUri.isNotBlank() }
        )
    )
}
