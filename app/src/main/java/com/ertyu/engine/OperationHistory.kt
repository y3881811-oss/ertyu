package com.ertyu.engine

import kotlinx.coroutines.flow.MutableStateFlow

/** 文件操作类型 */
enum class FileOpType(val label: String) {
    COPY("复制"),
    MOVE("移动"),
    RENAME("重命名"),
    DELETE("删除")
}

/** 一次操作里的单个条目（记录原位置与结果位置） */
data class FileOpItem(
    val fromUri: String,
    val toUri: String = "",
    val isDirectory: Boolean = false,
    val size: Long = 0L,
    /** 删除进回收站时的回收站条目 id（可撤销） */
    val trashId: String = ""
)

/** 一条可撤销的文件操作记录 */
data class FileOpRecord(
    val id: Long = System.currentTimeMillis(),
    val type: FileOpType,
    val title: String,
    val time: Long = System.currentTimeMillis(),
    val items: List<FileOpItem>,
    val undoable: Boolean = true
)

/**
 * 文件操作历史（本次运行内有效）。
 * 支持撤销：复制→删掉副本，移动→移回原处，重命名→改回原名，删除→从回收站恢复。
 */
object OperationHistory {
    private const val MAX_RECORDS = 50

    val records = MutableStateFlow<List<FileOpRecord>>(emptyList())

    fun add(record: FileOpRecord) {
        records.value = (listOf(record) + records.value).take(MAX_RECORDS)
    }

    fun remove(id: Long) {
        records.value = records.value.filterNot { it.id == id }
    }

    fun clear() {
        records.value = emptyList()
    }

    /**
     * 回收站条目被永久删除/清空后，让对应的删除记录失效或移除。
     * trashId == null 表示回收站被清空，所有删除记录都失效。
     */
    fun invalidateTrash(trashId: String?) {
        records.value = records.value.mapNotNull { rec ->
            if (rec.type != FileOpType.DELETE) return@mapNotNull rec
            val remaining = rec.items.filterNot { trashId == null || it.trashId == trashId }
            if (remaining.isEmpty()) return@mapNotNull null
            rec.copy(
                items = remaining,
                undoable = remaining.all { it.trashId.isNotBlank() }
            )
        }
    }
}
