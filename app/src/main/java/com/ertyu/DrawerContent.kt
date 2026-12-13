package com.ertyu

import androidx.compose.material.icons.filled.CheckCircle
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ertyu.engine.StorageScanner
import com.ertyu.model.HiddenExtHolder
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerContent(
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    // 👇 修复：使用 collectAsState 而不是直接读取 .value
    val settings by vm.settingsState.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val groupOn by com.ertyu.engine.GroupPrefs.enabled.collectAsState()
    val dateGroupOn by com.ertyu.engine.DateGroupPrefs.enabled.collectAsState()
    val swipeNavOn by com.ertyu.engine.SwipeNavPrefs.enabled.collectAsState()
    val onlyStarredOn by com.ertyu.engine.FileTagStore.onlyStarred.collectAsState()
    val syncScrollOn by com.ertyu.model.SyncScrollState.enabled.collectAsState()
    val volumes = remember { StorageScanner.scanAll() }
    var showAddDialog by remember { mutableStateOf(false) }

    ModalDrawerSheet(modifier = Modifier.fillMaxHeight()) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Column(modifier = Modifier.padding(20.dp)) {
                Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.height(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("EYU文件管理器", style = MaterialTheme.typography.titleLarge)
                Text("本地文件管理器", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()

            volumes.forEach { vol ->
                DrawerItem(vol.name, if (vol.isInternal) Icons.Default.PhoneAndroid else Icons.Default.SdCard) {
                    onDismiss()
                    vm.openDirectory(true, Uri.fromFile(File(vol.path)))
                }
            }

            if (settings.customPaths.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Text("自定义路径", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                settings.customPaths.forEach { path ->
                    val name = File(path).name.ifBlank { path }
                    Column(
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = {
                                onDismiss()
                                vm.openDirectory(true, Uri.fromFile(File(path)))
                            },
                            onLongClick = {
                                vm.removeCustomPath(path)
                                vm.showToast("已删除快捷路径")
                            }
                        )
                    ) {
                        NavigationDrawerItem(
                            label = { Text(name) },
                            icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                            selected = false,
                            onClick = {},
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }
                }
            }

            DrawerItem("添加本地路径", Icons.Default.Add) { showAddDialog = true }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            DrawerItem("连接 SMB 共享", Icons.Default.Storage) {
                onDismiss()
                vm.openSmbDialog()
            }
            DrawerItem("连接 SFTP 服务器", Icons.Default.Cloud) {
                onDismiss()
                vm.openSftp()
            }
            DrawerItem("连接 WebDAV", Icons.Default.Cloud) {
                onDismiss()
                vm.openWebDavClient()
            }
            DrawerItem("局域网设备发现", Icons.Default.Wifi) {
                onDismiss()
                vm.openLanScan()
            }
            DrawerItem("终端模拟器", Icons.Default.Terminal) {
                onDismiss()
                vm.openTerminal()
            }
            DrawerItem("Termux Home", Icons.Default.FolderSpecial) {
                onDismiss()
                vm.openTermuxHome(isLeft = true)
            }
            DrawerItem("进程管理器", Icons.Default.Memory) {
                onDismiss()
                vm.openProcessManager()
            }

            DrawerItem("全局内容搜索", Icons.Default.Search) {
                onDismiss()
                vm.startContentSearch(File("/storage/emulated/0"), " ") 
            }
            DrawerItem("重复文件清理", Icons.Default.DeleteSweep) {
                onDismiss()
                vm.closeDuplicateScan()
                vm.startDuplicateScan(File("/storage/emulated/0"))
            }

            DrawerItem("目录对比与同步", Icons.AutoMirrored.Filled.CompareArrows) {
                onDismiss()
                vm.openDirCompare()
            }
            DrawerItem("任务中心", Icons.Default.CheckCircle) {
                onDismiss()
                vm.openTaskCenter()
            }
            DrawerItem(
                if (dateGroupOn) "按日期分组：开" else "按日期分组：关",
                Icons.Default.CalendarMonth
            ) {
                onDismiss()
                val next = !dateGroupOn
                com.ertyu.engine.DateGroupPrefs.setEnabled(context, next)
                vm.showToast(if (next) "已按日期分组显示" else "已关闭日期分组")
            }
            DrawerItem(
                if (groupOn) "按类型分组：开" else "按类型分组：关",
                Icons.Default.Category
            ) {
                val next = !com.ertyu.engine.GroupPrefs.enabled.value
                com.ertyu.engine.GroupPrefs.setEnabled(context, next)
                vm.showToast(if (next) "已按类型分组显示" else "已恢复默认排序")
            }
            DrawerItem("当前目录放到桌面", Icons.AutoMirrored.Filled.AddToHomeScreen) {
                val cur = vm.leftPanel.value.currentUri?.path ?: "/storage/emulated/0"
                onDismiss()
                val label = java.io.File(cur).name.ifBlank { "EYU" }
                if (com.ertyu.engine.ShortcutHelper.createFolderShortcut(context, cur, label)) {
                    vm.showToast("已创建桌面快捷方式：$label")
                } else {
                    vm.showToast("创建失败：桌面可能已满或不支持")
                }
            }
            DrawerItem("批量新建文件夹", Icons.Default.CreateNewFolder) {
                onDismiss()
                vm.openBatchMkdir(true)
            }
            DrawerItem(if (onlyStarredOn) "只看星标：开" else "只看星标：关", Icons.Default.Star) {
                onDismiss()
                vm.setOnlyStarred(!onlyStarredOn)
            }
            DrawerItem("清理历史记录", Icons.Default.DeleteSweep) {
                onDismiss()
                com.ertyu.HistoryCleanupHolder.visible.value = true
            }
            DrawerItem("最近打开的文件", Icons.Default.History) {
                onDismiss()
                vm.openRecentFiles()
            }
            DrawerItem("目录树视图", Icons.Default.AccountTree) {
                onDismiss()
                vm.leftPanel.value.currentUri?.path?.let { p ->
                    vm.openDirTree(java.io.File(p))
                } ?: vm.showToast("当前目录不可用")
            }
            DrawerItem("存储用量总览", Icons.Default.Storage) {
                onDismiss()
                vm.openStorageOverview()
            }
            DrawerItem("设置桌面小组件目录", Icons.Default.Widgets) {
                onDismiss()
                vm.addDirWidget()
            }
            DrawerItem("剪贴板历史", Icons.Default.ContentCopy) {
                onDismiss()
                vm.openClipboardHistory()
            }
            DrawerItem(if (syncScrollOn) "同步滚动：开" else "同步滚动：关", Icons.Default.SwapHoriz) {
                onDismiss()
                vm.toggleSyncScroll()
            }
            DrawerItem("链接下载", Icons.Default.Download) {
                onDismiss()
                vm.openUrlDownload()
            }
            DrawerItem(if (swipeNavOn) "滑动手势：开" else "滑动手势：关", Icons.Default.Swipe) {
                onDismiss()
                val next = !swipeNavOn
                com.ertyu.engine.SwipeNavPrefs.set(context, next)
                vm.showToast(if (next) "已开启滑动导航（右滑返回/左滑进入）" else "已关闭滑动导航")
            }
            DrawerItem("标签与备注", Icons.AutoMirrored.Filled.Label) {
                onDismiss()
                vm.openTagOverview()
            }
            DrawerItem("存储读写测速", Icons.Default.Speed) {
                onDismiss()
                vm.openBenchmark()
            }
            DrawerItem("校验清单对比", Icons.AutoMirrored.Filled.CompareArrows) {
                onDismiss()
                vm.openManifestDiff()
            }
            DrawerItem("空文件/空目录清理", Icons.Default.CleaningServices) {
                onDismiss()
                vm.openEmptyClean()
                com.ertyu.model.CleanupToolsHolder.tool.value = "empty"
            }
            DrawerItem("重命名历史", Icons.Default.History) {
                onDismiss()
                vm.openRenameHistory()
                com.ertyu.model.CleanupToolsHolder.tool.value = "rename"
            }
            DrawerItem("最大文件夹 Top 20", Icons.Default.Leaderboard) {
                onDismiss()
                vm.openTopFolders()
                com.ertyu.model.CleanupToolsHolder.tool.value = "top"
            }
            DrawerItem("校验清单", Icons.Default.Verified) {
                onDismiss()
                vm.openManifestVerify()
                com.ertyu.model.ExtrasToolsHolder.tool.value = "manifest"
            }
            DrawerItem("目录深度对比", Icons.Default.Compare) {
                onDismiss()
                vm.openDeepCompare()
                com.ertyu.model.ExtrasToolsHolder.tool.value = "deep"
            }
            DrawerItem("扩展名统计", Icons.Default.PieChart) {
                onDismiss()
                vm.openExtStats()
                com.ertyu.model.ExtrasToolsHolder.tool.value = "stats"
            }
            DrawerItem("备份与同步", Icons.Default.Backup) {
                onDismiss()
                vm.openBackup()
            }
            DrawerItem("当前目录占用图", Icons.Default.GridView) {
                onDismiss()
                vm.leftPanel.value.currentUri?.path?.let { p ->
                    vm.openTreemap(java.io.File(p))
                } ?: vm.showToast("当前目录不可用")
            }
            DrawerItem("隐私空间", Icons.Default.Lock) {
                onDismiss()
                vm.openVault()
            }
            DrawerItem("隐藏的文件类型", Icons.Default.VisibilityOff) {
                onDismiss()
                HiddenExtHolder.visible.value = true
            }
            DrawerItem("空间分析", Icons.Default.PieChart) {
                onDismiss()
                vm.openSpaceAnalyzer()
            }
            DrawerItem("回收站", Icons.Default.DeleteForever) {
                onDismiss()
                vm.openRecycleBin()
            }
            DrawerItem("书签 / 最近访问", Icons.Default.Bookmark) {
                onDismiss()
                vm.openBookmarkPanel(true)
            }
            DrawerItem("已安装应用", Icons.Default.Apps) {
                onDismiss()
                vm.openInstalledApps()
            }
            DrawerItem("WebDAV 服务器", Icons.Default.Cloud) {
                onDismiss()
                WebDavStateHolder.state.value = WebDavStateHolder.state.value.copy(
                    sharePath = settings.webDavSharePath,
                    port = settings.webDavPort,
                    username = settings.webDavUsername,
                    password = settings.webDavPassword
                )
                vm.openWebDav()
            }
            DrawerItem("局域网共享 (FTP/Web)", Icons.Default.Share) {
                onDismiss()
                vm.openNetworkShare()
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            DrawerItem("关于软件", Icons.Default.Info) {
                onDismiss()
                vm.openAbout()
            }

            DrawerItem("设置", Icons.Default.Settings) {
                onDismiss()
                vm.openSettings()
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddDialog) {
        var inputPath by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("添加本地快捷路径") },
            text = {
                OutlinedTextField(
                    value = inputPath,
                    onValueChange = { inputPath = it },
                    placeholder = { Text("/storage/emulated/0/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (inputPath.isNotBlank()) {
                        val f = File(inputPath)
                        if (f.exists() && f.isDirectory) {
                            vm.addCustomPath(inputPath)
                            showAddDialog = false
                        } else {
                            vm.showToast("目录不存在")
                        }
                    }
                }) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun DrawerItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Icon(icon, contentDescription = null) },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    )
}