package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.ZipRepairEngine
import com.ertyu.model.FileItem
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.repairZip(item: FileItem) {
    val f = File(item.path)
    viewModelScope.launch {
        showToast("正在修复 ${item.name}…")
        val r = ZipRepairEngine.repair(f)
        r.onSuccess { (ok, fail) ->
            showToast(if (fail == 0) "修复完成：恢复 $ok 个条目" else "恢复 $ok 个条目，跳过 $fail 个损坏项")
            refresh(true)
            refresh(false)
        }.onFailure { showToast("修复失败：${it.message}") }
    }
}
