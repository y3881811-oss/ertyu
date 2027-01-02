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

fun MainViewModel.setCustomPrimary(argb: Long) {
    _settingsState.update { it.copy(customPrimary = argb) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "自定义主题色 -> ${argb.toString(16)}")
}

fun MainViewModel.setButtonShape(style: Int) {
    _settingsState.update { it.copy(buttonShape = style.coerceIn(0, 3)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "按钮形状 -> ${style.coerceIn(0, 3)}")
}

fun MainViewModel.setButtonStyle(style: Int) {
    _settingsState.update { it.copy(buttonStyle = style.coerceIn(0, 3)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "按钮风格 -> ${style.coerceIn(0, 3)}")
}

fun MainViewModel.setCornerStyle(style: Int) {
    _settingsState.update { it.copy(cornerStyle = style.coerceIn(0, 3)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "全局圆角 -> ${style.coerceIn(0, 3)}")
}

fun MainViewModel.setFontFamilyStyle(style: Int) {
    _settingsState.update { it.copy(fontFamilyStyle = style.coerceIn(0, 2)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "字体风格 -> ${style.coerceIn(0, 2)}")
}

fun MainViewModel.setFontScale(scale: Int) {
    _settingsState.update { it.copy(fontScale = scale.coerceIn(85, 130)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "字号缩放 -> ${scale.coerceIn(85, 130)}%")
}

fun MainViewModel.setTextColor(argb: Long) {
    _settingsState.update { it.copy(textColor = argb) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "文字颜色 -> ${argb.toString(16)}")
}

fun MainViewModel.setTopBarCenter(enabled: Boolean) {
    _settingsState.update { it.copy(topBarCenter = enabled) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "标题栏居中 -> $enabled")
}

/** 界面风格预设：一键设好圆角/按钮形状与风格/列表密度/字体/字号（不动颜色与背景） */
fun MainViewModel.applyStylePreset(index: Int) {
    val p = when (index) {
        1 -> intArrayOf(2, 3, 2, 0, 0, 95)  // 简约：直角、直角按钮、描边、紧凑
        2 -> intArrayOf(3, 0, 0, 2, 0, 105) // 圆润：大圆角、胶囊、宽松、字号略大
        3 -> intArrayOf(1, 2, 0, 1, 2, 100) // 经典：小圆角、小圆角按钮、衬线字体
        4 -> intArrayOf(1, 1, 1, 1, 1, 100) // 科技：圆角、等宽字体、浅色按钮
        else -> intArrayOf(0, 0, 0, 1, 0, 100) // 标准
    }
    _settingsState.update {
        it.copy(
            cornerStyle = p[0],
            buttonShape = p[1],
            buttonStyle = p[2],
            listDensity = p[3],
            fontFamilyStyle = p[4],
            fontScale = p[5]
        )
    }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "界面风格预设 -> $index")
}

fun MainViewModel.setEffectStyle(style: Int) {
    _settingsState.update { it.copy(effectStyle = style.coerceIn(0, 3)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "背景动效 -> ${style.coerceIn(0, 3)}")
}

fun MainViewModel.setPanelAlpha(percent: Int) {
    _settingsState.update { it.copy(panelAlpha = percent.coerceIn(40, 100)) }
    SettingsStore.save(getApplication(), _settingsState.value)
    AppLogger.i("Settings", "面板不透明度 -> ${percent.coerceIn(40, 100)}")
}

fun MainViewModel.setAppIcon(index: Int) {
    val i = index.coerceIn(0, 4)
    _settingsState.update { it.copy(appIcon = i) }
    SettingsStore.save(getApplication(), _settingsState.value)
    com.ertyu.engine.AppIcons.apply(getApplication(), i)
    AppLogger.i("Settings", "应用图标 -> $i")
}
