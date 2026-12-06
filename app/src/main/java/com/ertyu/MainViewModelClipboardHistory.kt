package com.ertyu

import com.ertyu.engine.ClipboardHistory
import com.ertyu.model.ClipboardHistoryHolder

fun MainViewModel.openClipboardHistory() {
    ClipboardHistoryHolder.visible.value = true
}

fun MainViewModel.closeClipboardHistory() {
    ClipboardHistoryHolder.visible.value = false
}

fun MainViewModel.copyToSystemClipboard(text: String) {
    val ctx = getApplication<android.app.Application>()
    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("EYU", text))
    ClipboardHistory.add(text)
    showToast("已复制")
}
