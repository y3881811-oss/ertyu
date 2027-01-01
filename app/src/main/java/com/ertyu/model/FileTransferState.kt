package com.ertyu.model

data class FileTransferState(
    val transferId: Long = 0L,
    val visible: Boolean = false,
    val title: String = "",
    val currentFile: String = "",
    val copiedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedText: String = "",
    val isDone: Boolean = false,
    val error: String? = null,
    val warning: String? = null,
    // 按条目计数的进度（压缩/解压引擎回调的是条目数，不是字节数）
    val countMode: Boolean = false,
    val doneItems: Int = 0,
    val totalItems: Int = 0
) {
    val progress: Float
        get() = if (countMode) {
            if (totalItems <= 0) 0f
            else (doneItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
        } else if (totalBytes <= 0) 0f
        else (copiedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class TransferProgress(
    val copied: Long,
    val total: Long,
    val currentFileName: String,
    val speed: Long
)
