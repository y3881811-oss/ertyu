package com.ertyu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.ertyu.MainActivity
import com.ertyu.R

/** 桌面小组件：点击打开指定目录 */
class DirWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> updateOne(context, manager, id) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { DirShortcutPrefs.remove(context, it) }
    }

    companion object {
        fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val path = DirShortcutPrefs.get(context, id)
            val views = RemoteViews(context.packageName, R.layout.widget_dir)
            views.setTextViewText(
                R.id.widget_label,
                if (path.isNullOrBlank()) "EYU：未设置目录" else "EYU：${path.substringAfterLast('/')}"
            )
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("widget_dir", path ?: "")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(id, views)
        }

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, DirWidgetProvider::class.java)
            )
            ids.forEach { updateOne(context, manager, it) }
        }
    }
}
