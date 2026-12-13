package com.ertyu

import com.ertyu.engine.FileTagStore
import com.ertyu.model.FileItem

fun MainViewModel.toggleStar(items: List<FileItem>) {
    if (items.isEmpty()) return
    val allStarred = items.all { FileTagStore.isStarred(it.path) }
    items.forEach { FileTagStore.setStarred(it.path, !allStarred) }
    showToast(if (allStarred) "已取消星标 ${items.size} 项" else "已加星标 ${items.size} 项")
}

fun MainViewModel.setOnlyStarred(on: Boolean) {
    FileTagStore.setOnlyStarred(on)
    showToast(if (on) "只显示星标文件" else "已显示全部文件")
    refresh(true)
    refresh(false)
}
