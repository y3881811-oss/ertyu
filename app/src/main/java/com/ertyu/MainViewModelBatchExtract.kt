package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.ArchiveEngine
import com.ertyu.model.FileItem
import com.ertyu.model.FileTransferStateHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** 多选压缩包：每个解压到当前目录下与压缩包同名的文件夹 */
fun MainViewModel.batchExtractEach(items: List<FileItem>) {
    if (items.isEmpty()) return
    val parent = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        var ok = 0
        var fail = 0
        items.forEachIndexed { i, item ->
            _fileTransferState.update {
                it.copy(visible = true, title = "批量解压 ${i + 1}/${items.size}", currentFile = item.name)
            }
            val src = File(item.path)
            val target = File(parent, item.name.substringBefore('.'))
            val r = ArchiveEngine.extract(src, target)
            if (r.isSuccess) ok++ else {
                fail++
                AppLogger.e("BatchExtract", "解压失败 ${item.name}", r.exceptionOrNull())
            }
        }
        _fileTransferState.update { it.copy(visible = false) }
        showToast(if (fail == 0) "已解压 $ok 个压缩包" else "成功 $ok，失败 $fail")
        refresh(true)
    }
}
