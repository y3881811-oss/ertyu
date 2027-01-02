package com.ertyu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ertyu.engine.LanguagePrefs

/** 中文 → 英文：主要界面（抽屉 / 设置 / 工具栏）用。未收录的字符串原样显示中文。 */
private val EN_MAP: Map<String, String> = mapOf(
    // 抽屉分组
    "存储位置" to "Storage",
    "网络与远程" to "Network & Remote",
    "系统工具" to "System Tools",
    "文件管理" to "File Management",
    "清理与分析" to "Cleanup & Analysis",
    "安全与隐私" to "Security & Privacy",
    "同步与备份" to "Sync & Backup",
    "显示与手势" to "Display & Gestures",
    // 存储位置
    "SAF 授权目录…" to "SAF authorized folders…",
    "外接存储（USB OTG / SD 卡）" to "External storage (USB OTG / SD)",
    "添加本地路径" to "Add local path",
    // 网络与远程
    "网络位置（主面板浏览）" to "Network locations (in file panel)",
    "连接管理（已保存）" to "Connections (saved)",
    "连接 SMB 共享" to "Connect SMB share",
    "连接 SFTP 服务器" to "Connect SFTP server",
    "连接 FTP 服务器" to "Connect FTP server",
    "连接 WebDAV" to "Connect WebDAV",
    "局域网设备发现" to "Discover LAN devices",
    "蓝牙/WiFi Direct 传文件" to "Bluetooth / WiFi Direct transfer",
    "局域网共享 (FTP/Web)" to "LAN sharing (FTP/Web)",
    "WebDAV 服务器" to "WebDAV server",
    "链接下载" to "Download from URL",
    // 系统工具
    "终端模拟器" to "Terminal",
    "Termux Home" to "Termux Home",
    "进程管理器" to "Process manager",
    "全局内容搜索" to "Global content search",
    "任务中心" to "Task center",
    "实时内存占用" to "Memory monitor",
    // 文件管理
    "操作历史与撤销" to "Operation history & undo",
    "媒体库（图片/视频/音频）" to "Media library (photos/videos/audio)",
    "新建文件（模板）" to "New file (template)",
    "重复文件清理" to "Duplicate cleaner",
    "目录对比与同步" to "Directory compare & sync",
    "目录树视图" to "Directory tree",
    "书签 / 最近访问" to "Bookmarks / Recents",
    "智能文件夹" to "Smart folders",
    "已安装应用" to "Installed apps",
    "最近打开的文件" to "Recent files",
    "批量新建文件夹" to "Batch create folders",
    "批量新建文件" to "Batch create files",
    "只看星标：开" to "Starred only: on",
    "只看星标：关" to "Starred only: off",
    "标签与备注" to "Tags & notes",
    // 清理与分析
    "空文件/空目录清理" to "Empty files/folders",
    "重命名历史" to "Rename history",
    "最大文件夹 Top 20" to "Top 20 largest folders",
    "清理历史记录" to "Clean history",
    "空间分析" to "Storage analyzer",
    "相似图片清理" to "Similar image cleaner",
    "当前目录占用图" to "Folder treemap",
    "存储用量总览" to "Storage overview",
    "扩展名统计" to "Extension stats",
    "目录深度对比" to "Deep directory compare",
    // 安全与隐私
    "隐私空间" to "Private vault",
    "隐藏的文件类型" to "Hidden file types",
    "回收站" to "Recycle bin",
    "校验清单" to "Checksum manifest",
    "校验清单对比" to "Compare manifests",
    // 同步与备份
    "备份与同步" to "Backup & sync",
    // 显示与手势
    "设置桌面小组件目录" to "Widget folders",
    "剪贴板历史" to "Clipboard history",
    "同步滚动：开" to "Sync scroll: on",
    "同步滚动：关" to "Sync scroll: off",
    "滑动手势：开" to "Swipe gestures: on",
    "滑动手势：关" to "Swipe gestures: off",
    "当前目录放到桌面" to "Add folder to home screen",
    "二维码工具" to "QR code tools",
    "关于软件" to "About",
    "设置" to "Settings",
    // 设置页
    "主题" to "Theme",
    "跟随系统" to "System",
    "浅色" to "Light",
    "深色" to "Dark",
    "列表密度" to "List density",
    "紧凑" to "Compact",
    "标准" to "Standard",
    "宽松" to "Comfortable",
    "强调色" to "Accent color",
    "Material You 动态取色（Android 12+）" to "Material You dynamic color (Android 12+)",
    "跟随壁纸取色，开启后忽略上面的强调色" to "Colors follow your wallpaper; overrides accent color",
    "语言 / Language" to "Language / 语言",
    "面板模式" to "Panel mode",
    "自动" to "Auto",
    "双面板" to "Dual panel",
    "单面板" to "Single panel",
    "浏览" to "Browsing",
    "默认显示隐藏文件" to "Show hidden files by default",
    "隐藏系统文件" to "Hide system folders",
    "显示图片/视频缩略图" to "Show image/video thumbnails",
    "使用回收站" to "Use recycle bin",
    // 文件面板工具栏
    "过滤" to "Filter",
    "筛选中" to "Filtering",
    "导出" to "Export",
    "导出当前列表为 CSV" to "Export current list as CSV",
    "导出当前列表为 HTML" to "Export current list as HTML",
    "列表视图" to "List view",
    "网格视图" to "Grid view",
    "显示隐藏文件" to "Show hidden files",
    "切换面板" to "Switch panel",
    "菜单" to "Menu",
    "上级目录" to "Up"
)

/** Compose 内取当前语言的翻译；未收录的中文返回原文 */
@Composable
fun tr(zh: String): String {
    val en by LanguagePrefs.english.collectAsState()
    if (!en) return zh
    return EN_MAP[zh] ?: zh
}
