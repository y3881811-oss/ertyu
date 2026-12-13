package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.model.FileItem
import com.ertyu.model.MoveToHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openMoveTo(isLeft: Boolean, items: List<FileItem>) {
    if (items.isEmpty()) return
    MoveToHolder.state.value = com.ertyu.model.MoveToState(
        visible = true, isLeft = isLeft, paths = items.map { it.path }
    )
}

fun MainViewModel.closeMoveTo() {
    MoveToHolder.state.value = com.ertyu.model.MoveToState()
}

fun MainViewModel.runMoveTo(targetPath: String) {
    val st = MoveToHolder.state.value
    if (st.busy) return
    val target = File(targetPath.trim())
    if (!target.isDirectory) {
        showToast("目标目录不存在：${targetPath}")
        return
    }
    // 防止把目录移进自己
    if (st.paths.any { target.absolutePath.startsWith(it) }) {
        showToast("不能把文件夹移动到它自己里面")
        return
    }
    viewModelScope.launch {
        MoveToHolder.state.update { it.copy(busy = true) }
        var ok = 0
        var fail = 0
        st.paths.forEach { path ->
            val src = File(path)
            val r = engine.move(android.net.Uri.fromFile(src), android.net.Uri.fromFile(target))
            if (r) ok++ else fail++
        }
        MoveToHolder.state.update { it.copy(busy = false) }
        AppLogger.i("MoveTo", "移动完成：成功 $ok，失败 $fail")
        showToast(if (fail == 0) "已移动 $ok 项" else "成功 $ok，失败 $fail")
        MoveToHolder.state.value = com.ertyu.model.MoveToState()
        refresh(st.isLeft)
        refresh(!st.isLeft)
    }
}
