package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ArchiveEngine
import com.ertyu.model.BatchExtractPwdHolder
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openBatchExtractWithPassword(items: List<FileItem>) {
    val archives = items.filter { !it.isDirectory && com.ertyu.model.ArchiveFormat.isArchive(it.name) }
    if (archives.isEmpty()) {
        showToast("选中的项目里没有压缩包")
        return
    }
    BatchExtractPwdHolder.state.value = com.ertyu.model.BatchExtractPwdState(
        visible = true, paths = archives.map { it.path }, total = archives.size
    )
}

fun MainViewModel.closeBatchExtractPwd() {
    BatchExtractPwdHolder.state.value = com.ertyu.model.BatchExtractPwdState()
}

fun MainViewModel.runBatchExtractPwd(password: String) {
    val st = BatchExtractPwdHolder.state.value
    if (st.busy) return
    val parent = leftPanel.value.currentUri?.path?.let(::File) ?: run {
        showToast("左面板目录不可用")
        return
    }
    viewModelScope.launch {
        BatchExtractPwdHolder.state.update { it.copy(busy = true, done = 0) }
        var ok = 0
        var fail = 0
        st.paths.forEachIndexed { i, path ->
            BatchExtractPwdHolder.state.update { it.copy(done = i) }
            val src = File(path)
            val target = File(parent, src.name.substringBefore('.'))
            val r = ArchiveEngine.extract(src, target, password)
            if (r.isSuccess) ok++ else fail++
        }
        BatchExtractPwdHolder.state.update { it.copy(busy = false, done = st.paths.size) }
        showToast(if (fail == 0) "已解压 $ok 个压缩包" else "成功 $ok，失败 $fail（密码可能不对）")
        BatchExtractPwdHolder.state.value = com.ertyu.model.BatchExtractPwdState()
        refresh(true)
    }
}
