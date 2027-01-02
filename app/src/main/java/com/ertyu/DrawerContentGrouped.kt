package com.ertyu

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ertyu.engine.StorageScanner
import com.ertyu.model.HiddenExtHolder
import java.io.File

/**
 * 抽屉菜单（按功能类型分组折叠版）。
 * 点击分组标题展开/收起，展开后才显示该组功能，避免一长列平铺。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerContentGrouped(
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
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

            // ===== 1. 存储位置 =====
            DrawerGroup("存储位置", Icons.Default.SdCard) {
                DrawerItem("SAF 授权目录…", Icons.Default.Link) { onDismiss(); com.ertyu.model.SafManagerHolder.visible.value = true }
                DrawerItem("外接存储（USB OTG / SD 卡）", Icons.Default.SdCard) { onDismiss(); vm.openExternalStorage() }
                volumes.forEach { vol ->
                    DrawerItem(vol.name, if (vol.isInternal) Icons.Default.PhoneAndroid else Icons.Default.SdCard) {
                        onDismiss()
                        vm.openDirectory(true, Uri.fromFile(File(vol.path)))
                    }
                }
                if (settings.customPaths.isNotEmpty()) {
                    Text("自定义路径", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                    settings.customPaths.forEach { path ->
                        val name = File(path).name.ifBlank { path }
                        Column(modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { onDismiss(); vm.openDirectory(true, Uri.fromFile(File(path))) },
                            onLongClick = { vm.removeCustomPath(path); vm.showToast("已删除快捷路径") }
                        )) {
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
            }

            // ===== 2. 网络与远程 =====
            DrawerGroup("网络与远程", Icons.Default.Cloud) {
                DrawerItem("网络位置（主面板浏览）", Icons.Default.Cloud) { onDismiss(); vm.openRemoteManager() }
                DrawerItem("连接管理（已保存）", Icons.Default.Link) { onDismiss(); vm.openConnectionManager() }
                DrawerItem("连接 SMB 共享", Icons.Default.Storage) { onDismiss(); vm.openSmbDialog() }
                DrawerItem("连接 SFTP 服务器", Icons.Default.Cloud) { onDismiss(); vm.openSftp() }
                DrawerItem("连接 FTP 服务器", Icons.Default.Cloud) { onDismiss(); vm.openFtp() }
                DrawerItem("连接 WebDAV", Icons.Default.Cloud) { onDismiss(); vm.openWebDavClient() }
                DrawerItem("局域网设备发现", Icons.Default.Wifi) { onDismiss(); vm.openLanScan() }
                DrawerItem("蓝牙/WiFi Direct 传文件", Icons.Default.PhoneAndroid) {
                    onDismiss()
                    val sel = vm.leftPanel.value.selectedUris.toList()
                    vm.openP2p(sel)
                }
                DrawerItem("局域网共享 (FTP/Web)", Icons.Default.Share) { onDismiss(); vm.openNetworkShare() }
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
                DrawerItem("链接下载", Icons.Default.Download) { onDismiss(); vm.openUrlDownload() }
            }

            // ===== 3. 系统工具 =====
            DrawerGroup("系统工具", Icons.Default.Terminal) {
                DrawerItem("终端模拟器", Icons.Default.Terminal) { onDismiss(); vm.openTerminal() }
                DrawerItem("Termux Home", Icons.Default.FolderSpecial) { onDismiss(); vm.openTermuxHome(isLeft = true) }
                DrawerItem("进程管理器", Icons.Default.Memory) { onDismiss(); vm.openProcessManager() }
                DrawerItem("全局内容搜索", Icons.Default.Search) { onDismiss(); vm.startContentSearch(File("/storage/emulated/0"), " ") }
                DrawerItem("任务中心", Icons.Default.CheckCircle) { onDismiss(); vm.openTaskCenter() }
                DrawerItem("实时内存占用", Icons.Default.Memory) { onDismiss(); vm.openMemoryMonitor() }
            }

            // ===== 4. 文件管理 =====
            DrawerGroup("文件管理", Icons.Default.Folder) {
                DrawerItem("操作历史与撤销", Icons.Default.History) { onDismiss(); vm.openOperationHistory() }
                DrawerItem("媒体库（图片/视频/音频）", Icons.Default.GridView) { onDismiss(); vm.openMediaLibrary() }
                DrawerItem("新建文件（模板）", Icons.Default.CreateNewFolder) { onDismiss(); vm.openFileTemplate(true) }
                DrawerItem("重复文件清理", Icons.Default.DeleteSweep) {
                    onDismiss(); vm.closeDuplicateScan(); vm.startDuplicateScan(File("/storage/emulated/0"))
                }
                DrawerItem("目录对比与同步", Icons.AutoMirrored.Filled.CompareArrows) { onDismiss(); vm.openDirCompare() }
                DrawerItem("目录树视图", Icons.Default.AccountTree) {
                    onDismiss()
                    vm.leftPanel.value.currentUri?.path?.let { vm.openDirTree(File(it)) } ?: vm.showToast("当前目录不可用")
                }
                DrawerItem("书签 / 最近访问", Icons.Default.Bookmark) { onDismiss(); vm.openBookmarkPanel(true) }
                DrawerItem("智能文件夹", Icons.Default.FolderSpecial) { onDismiss(); vm.openSearch(true) }
                DrawerItem("已安装应用", Icons.Default.Apps) { onDismiss(); vm.openInstalledApps() }
                DrawerItem("最近打开的文件", Icons.Default.History) { onDismiss(); vm.openRecentFiles() }
                DrawerItem("批量新建文件夹", Icons.Default.CreateNewFolder) { onDismiss(); vm.openBatchMkdir(true) }
                DrawerItem("批量新建文件", Icons.AutoMirrored.Filled.NoteAdd) { onDismiss(); vm.openBatchNewFile(true) }
                DrawerItem(if (onlyStarredOn) "只看星标：开" else "只看星标：关", Icons.Default.Star) {
                    onDismiss(); vm.setOnlyStarred(!onlyStarredOn)
                }
                DrawerItem("标签与备注", Icons.AutoMirrored.Filled.Label) { onDismiss(); vm.openTagOverview() }
            }

            // ===== 5. 清理与分析 =====
            DrawerGroup("清理与分析", Icons.Default.CleaningServices) {
                DrawerItem("空文件/空目录清理", Icons.Default.CleaningServices) {
                    onDismiss(); vm.openEmptyClean(); com.ertyu.model.CleanupToolsHolder.tool.value = "empty"
                }
                DrawerItem("重命名历史", Icons.Default.History) {
                    onDismiss(); vm.openRenameHistory(); com.ertyu.model.CleanupToolsHolder.tool.value = "rename"
                }
                DrawerItem("最大文件夹 Top 20", Icons.Default.Leaderboard) {
                    onDismiss(); vm.openTopFolders(); com.ertyu.model.CleanupToolsHolder.tool.value = "top"
                }
                DrawerItem("清理历史记录", Icons.Default.DeleteSweep) {
                    onDismiss(); com.ertyu.HistoryCleanupHolder.visible.value = true
                }
                DrawerItem("空间分析", Icons.Default.PieChart) { onDismiss(); vm.openSpaceAnalyzer() }
                DrawerItem("相似图片清理", Icons.Default.GridView) {
                    onDismiss()
                    vm.closeSimilarImageScan()
                    vm.startSimilarImageScan(File("/storage/emulated/0"))
                }
                DrawerItem("当前目录占用图", Icons.Default.GridView) {
                    onDismiss()
                    vm.leftPanel.value.currentUri?.path?.let { vm.openTreemap(File(it)) } ?: vm.showToast("当前目录不可用")
                }
                DrawerItem("存储用量总览", Icons.Default.Storage) { onDismiss(); vm.openStorageOverview() }
                DrawerItem("扩展名统计", Icons.Default.PieChart) {
                    onDismiss(); vm.openExtStats(); com.ertyu.model.ExtrasToolsHolder.tool.value = "stats"
                }
                DrawerItem("目录深度对比", Icons.Default.Compare) {
                    onDismiss(); vm.openDeepCompare(); com.ertyu.model.ExtrasToolsHolder.tool.value = "deep"
                }
            }

            // ===== 6. 安全与隐私 =====
            DrawerGroup("安全与隐私", Icons.Default.Lock) {
                DrawerItem("隐私空间", Icons.Default.Lock) { onDismiss(); vm.openVault() }
                DrawerItem("隐藏的文件类型", Icons.Default.VisibilityOff) { onDismiss(); HiddenExtHolder.visible.value = true }
                DrawerItem("回收站", Icons.Default.DeleteForever) { onDismiss(); vm.openRecycleBin() }
                DrawerItem("校验清单", Icons.Default.Verified) {
                    onDismiss(); vm.openManifestVerify(); com.ertyu.model.ExtrasToolsHolder.tool.value = "manifest"
                }
                DrawerItem("校验清单对比", Icons.AutoMirrored.Filled.CompareArrows) { onDismiss(); vm.openManifestDiff() }
            }

            // ===== 7. 同步与备份 =====
            DrawerGroup("同步与备份", Icons.Default.Backup) {
                DrawerItem("备份与同步", Icons.Default.Backup) { onDismiss(); vm.openBackup() }
            }

            // ===== 8. 显示与手势 =====
            DrawerGroup("显示与手势", Icons.Default.Category) {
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
                DrawerItem("设置桌面小组件目录", Icons.Default.Widgets) { onDismiss(); vm.addDirWidget() }
                DrawerItem("剪贴板历史", Icons.Default.ContentCopy) { onDismiss(); vm.openClipboardHistory() }
                DrawerItem(if (syncScrollOn) "同步滚动：开" else "同步滚动：关", Icons.Default.SwapHoriz) {
                    onDismiss(); vm.toggleSyncScroll()
                }
                DrawerItem(if (swipeNavOn) "滑动手势：开" else "滑动手势：关", Icons.Default.Swipe) {
                    onDismiss()
                    val next = !swipeNavOn
                    com.ertyu.engine.SwipeNavPrefs.set(context, next)
                    vm.showToast(if (next) "已开启滑动导航（右滑返回/左滑进入）" else "已关闭滑动导航")
                }
                DrawerItem("当前目录放到桌面", Icons.AutoMirrored.Filled.AddToHomeScreen) {
                    val cur = vm.leftPanel.value.currentUri?.path ?: "/storage/emulated/0"
                    onDismiss()
                    val label = File(cur).name.ifBlank { "EYU" }
                    if (com.ertyu.engine.ShortcutHelper.createFolderShortcut(context, cur, label)) {
                        vm.showToast("已创建桌面快捷方式：$label")
                    } else {
                        vm.showToast("创建失败：桌面可能已满或不支持")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            // ===== 9. 其他 =====
            DrawerItem("二维码工具", Icons.Default.QrCode) { onDismiss(); vm.openQrCode() }
            DrawerItem("关于软件", Icons.Default.Info) { onDismiss(); vm.openAbout() }
            DrawerItem("设置", Icons.Default.Settings) { onDismiss(); vm.openSettings() }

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
                            vm.addCustomPath(inputPath); showAddDialog = false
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

/** 可折叠分组标题：点击整行展开/收起 */
@Composable
private fun DrawerGroup(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = { expanded = !expanded })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.padding(horizontal = 8.dp))
            Text(tr(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                contentDescription = if (expanded) "收起" else "展开"
            )
        }
        if (expanded) {
            content()
        }
    }
}

@Composable
private fun DrawerItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(tr(label)) },
        icon = { Icon(icon, contentDescription = null) },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    )
}
