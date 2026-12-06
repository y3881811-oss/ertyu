package com.ertyu

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import com.ertyu.widget.DirShortcutPrefs
import com.ertyu.widget.DirWidgetProvider

fun MainViewModel.addDirWidget() {
    val ctx = getApplication<Application>()
    val path = leftPanel.value.currentUri?.path
    if (path.isNullOrBlank()) {
        showToast("当前左面板目录不可用")
        return
    }
    val manager = AppWidgetManager.getInstance(ctx)
    val provider = ComponentName(ctx, DirWidgetProvider::class.java)
    val ids = manager.getAppWidgetIds(provider)
    if (ids.isEmpty()) {
        showToast("请先长按桌面添加「EYU 目录快捷方式」小组件")
        return
    }
    // 给最近添加的一个（id 最大）设置目录
    val id = ids.maxOrNull() ?: return
    DirShortcutPrefs.save(ctx, id, path)
    DirWidgetProvider.updateOne(ctx, manager, id)
    showToast("小组件已指向当前目录")
}
