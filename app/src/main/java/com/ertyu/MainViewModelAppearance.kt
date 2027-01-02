package com.ertyu

import com.ertyu.engine.AppLogger
import com.ertyu.engine.SettingsStore
import kotlinx.coroutines.flow.update

/** 外观设置：主题模式（0 跟随系统 / 1 浅色 / 2 深色）+ 强调色索引 */
fun MainViewModel.setThemeMode(mode: Int) {
    _settingsState.update { it.copy(themeMode = mode.coerceIn(0, 2)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "主题模式 -> $mode")
}

fun MainViewModel.setAccentColor(index: Int) {
    _settingsState.update { it.copy(accentColor = index.coerceAtLeast(0)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "强调色 -> $index")
}

fun MainViewModel.setDynamicColor(enabled: Boolean) {
    _settingsState.update { it.copy(dynamicColor = enabled) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "Material You 动态取色 -> $enabled")
}
