package com.ertyu.engine

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * 应用图标风格（内置 5 套，通过 manifest 里的 activity-alias 切换启动器图标）。
 * 主题包字段 "appIcon": default / pink / purple / blue / ink。
 */
object AppIcons {
    private val ALIASES = listOf(
        "com.ertyu.IconDefault",
        "com.ertyu.IconPink",
        "com.ertyu.IconPurple",
        "com.ertyu.IconBlue",
        "com.ertyu.IconInk"
    )
    private val NAMES = listOf("default", "pink", "purple", "blue", "ink")
    val labels = listOf("默认", "粉色", "紫色", "蓝色", "墨色")

    fun idOf(name: String?): Int {
        val n = name?.trim()?.lowercase().orEmpty()
        val i = NAMES.indexOf(n)
        return if (i >= 0) i else 0
    }

    fun nameOf(index: Int): String = NAMES.getOrElse(index.coerceIn(0, NAMES.size - 1)) { "default" }

    fun apply(context: Context, index: Int) {
        val target = index.coerceIn(0, ALIASES.size - 1)
        val pm = context.packageManager
        try {
            ALIASES.forEachIndexed { idx, name ->
                val comp = ComponentName(context.packageName, name)
                val want = if (idx == target) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                if (pm.getComponentEnabledSetting(comp) != want) {
                    pm.setComponentEnabledSetting(comp, want, PackageManager.DONT_KILL_APP)
                }
            }
        } catch (_: Throwable) {
        }
    }
}
