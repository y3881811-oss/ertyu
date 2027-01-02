package com.ertyu.model

enum class PanelMode(val label: String) {
    AUTO("自动（横屏/平板双面板，竖屏单面板）"),
    DUAL("始终双面板"),
    SINGLE("始终单面板")
}

data class AppSettings(
    val panelMode: PanelMode = PanelMode.AUTO,
    val showHiddenByDefault: Boolean = false,
    val sortModeDefault: SortMode = SortMode.NAME_ASC,
    val isGridMode: Boolean = false,
    val useRecycleBin: Boolean = true,
    val engineType: Int = 0, // 0: 普通, 1: Shizuku, 2: Root
    val webDavSharePath: String = "",
    val webDavPort: Int = 7326,
    val webDavUsername: String = "mtfm",
    val webDavPassword: String = "mtfm123",
    val customPaths: List<String> = emptyList(),
    val themeMode: Int = 0,   // 0 跟随系统 / 1 浅色 / 2 深色
    val accentColor: Int = 0, // 强调色索引
    val listDensity: Int = 1, // 0 紧凑 / 1 标准 / 2 宽松
    val dynamicColor: Boolean = false, // Material You 动态取色（Android 12+）
    val customPrimary: Long = 0L, // 自定义主题主色 ARGB（0=未启用，用强调色预设）
    val buttonShape: Int = 0, // 0 胶囊 / 1 圆角 / 2 小圆角 / 3 直角
    val buttonStyle: Int = 0, // 0 填充 / 1 浅色 / 2 描边 / 3 文字
    val cornerStyle: Int = 0, // 0 标准 / 1 小圆角 / 2 直角 / 3 大圆角
    val fontFamilyStyle: Int = 0, // 0 系统 / 1 等宽 / 2 衬线
    val fontScale: Int = 100, // 全局字号缩放 85..130（百分比）
    val textColor: Long = 0L, // 自定义正文文字颜色 ARGB（0=默认）
    val topBarCenter: Boolean = false, // 标题栏标题居中
    val effectStyle: Int = 0, // 背景动效：0 关闭 / 1 花瓣 / 2 星光 / 3 花瓣+星光
    val panelAlpha: Int = 100, // 面板/卡片不透明度 40..100
    val appIcon: Int = 0 // 应用图标：0 默认 / 1 粉 / 2 紫 / 3 蓝 / 4 墨
) {
    val isSinglePanel: Boolean get() = panelMode == PanelMode.SINGLE
    val isDualPanel: Boolean get() = panelMode == PanelMode.DUAL
}
