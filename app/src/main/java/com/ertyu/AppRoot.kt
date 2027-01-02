package com.ertyu

import com.ertyu.model.IncomingShareHolder
import com.ertyu.model.ManifestHolder
import com.ertyu.model.WebDavClientHolder
import com.ertyu.model.TaskCenterHolder
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.ertyu.model.BatchChecksumHolder
import com.ertyu.model.BatchInstallHolder
import com.ertyu.model.DirCompareHolder
import com.ertyu.model.HiddenExtHolder
import com.ertyu.model.LanScanHolder
import com.ertyu.model.LogStateHolder
import com.ertyu.model.SftpHolder
import com.ertyu.model.FtpHolder
import com.ertyu.model.SafeModeHolder
import com.ertyu.model.SpaceAnalyzerHolder
import com.ertyu.model.AppLockHolder
import com.ertyu.model.DirTreeHolder
import com.ertyu.HistoryCleanupHolder
import com.ertyu.model.RecentFilesHolder
import com.ertyu.model.StorageOverviewHolder
import com.ertyu.model.TtsHolder
import com.ertyu.model.BackupHolder
import com.ertyu.model.PdfHolder
import com.ertyu.model.ClipboardHistoryHolder
import com.ertyu.model.CleanupToolsHolder
import com.ertyu.model.TagOverviewHolder
import com.ertyu.model.DexAnalysisHolder
import com.ertyu.model.ExtrasToolsHolder
import com.ertyu.model.TreemapHolder
import com.ertyu.model.VaultHolder

@Composable
fun AppRoot(vm: MainViewModel) {
    val context = LocalContext.current

    // 从其他应用分享进来的文件：等目录加载完再导入
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500)
        val pending = IncomingShareHolder.uris.value
        if (pending.isNotEmpty()) {
            IncomingShareHolder.uris.value = emptyList()
            vm.importDroppedUris(pending, targetIsLeft = true)
        }
    }

    // 上次触发的安装是否真的装上了：没装上就提示一次（安装包还在缓存里）
    LaunchedEffect(Unit) {
        com.ertyu.engine.PendingInstall.takeOutcome(context)?.let { o ->
            if (!o.success) {
                vm.showToast("上次更新未完成（可能被取消了），安装包仍在缓存，可重新下载安装")
            }
        }
    }

    // ================== 状态收集 ==================
    val editor by vm.editor.collectAsState()
    val imageViewer by vm.imageViewer.collectAsState()
    val hexViewerState by vm.hexViewerState.collectAsState()
    val searchState by vm.searchState.collectAsState()
    val apkState by vm.apkInfoState.collectAsState()
    val apkBrowserState by vm.apkBrowserState.collectAsState()
    val bookmarkState by vm.bookmarkPanelState.collectAsState()
    val installedAppsState by vm.installedAppsState.collectAsState()
    val settingsVisible by vm.settingsVisible.collectAsState()
    val helpVisible by vm.helpVisible.collectAsState()

    // 新增的关于界面状态
    val aboutVisible by _aboutVisible.collectAsState()
    // 新增的日志界面状态
    val logState by LogStateHolder.state.collectAsState()
    val safeModeState by SafeModeHolder.state.collectAsState()

    // 各种 Holder 状态
    val signerState by ApkToolsState.signerState.collectAsState()
    val dexViewerState by ApkToolsState.dexViewerState.collectAsState()
    val diffState by DiffStateHolder.state.collectAsState()
    val webDavState by WebDavStateHolder.state.collectAsState()
    val archiveViewerState by ArchiveViewerStateHolder.state.collectAsState()
    val videoPlayerState by VideoPlayerStateHolder.state.collectAsState()
    val audioPlayerState by AudioPlayerStateHolder.state.collectAsState()
    val galleryState by GalleryStateHolder.state.collectAsState()
    val sqliteState by SqliteStateHolder.state.collectAsState()
    val networkState by NetworkShareStateHolder.state.collectAsState()
    val fontState by FontPreviewStateHolder.state.collectAsState()
    val recycleBinState by RecycleBinStateHolder.state.collectAsState()
    val spaceAnalyzerState by SpaceAnalyzerHolder.state.collectAsState()
    val hiddenExtVisible by HiddenExtHolder.visible.collectAsState()
    val vaultState by VaultHolder.state.collectAsState()
    val treemapState by TreemapHolder.state.collectAsState()
    val backupState by BackupHolder.state.collectAsState()
    val extrasTool by ExtrasToolsHolder.tool.collectAsState()
    val cleanupTool by CleanupToolsHolder.tool.collectAsState()
    val tagOverview by TagOverviewHolder.state.collectAsState()
    val dexTool by DexAnalysisHolder.state.collectAsState()
    val clipHistoryVisible by ClipboardHistoryHolder.visible.collectAsState()
    val pdfState by PdfHolder.state.collectAsState()
    val dirCompareState by DirCompareHolder.state.collectAsState()
    val batchChecksumState by BatchChecksumHolder.state.collectAsState()
    val sftpState by SftpHolder.state.collectAsState()
    val ftpState by FtpHolder.state.collectAsState()
    val batchInstallState by BatchInstallHolder.state.collectAsState()
    val lanScanState by LanScanHolder.state.collectAsState()
    val taskCenterVisible by TaskCenterHolder.visible.collectAsState()
    val manifestState by ManifestHolder.state.collectAsState()
    val webDavClientState by WebDavClientHolder.state.collectAsState()

    val terminalState by TerminalStateHolder.state.collectAsState()
    val processState by TerminalStateHolder.processState.collectAsState()

    // 高级功能状态
    val contentSearchState by vm.contentSearchState.collectAsState()
    val duplicateScanState by vm.duplicateScanState.collectAsState()
    val similarImageState by vm.similarImageState.collectAsState()

    // ================== SAF 授权逻辑（通用） ==================
    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
                vm.onSafGranted(uri, _safRequestState.value.targetIsLeft)
            } catch (e: Exception) {
                vm.showToast("获取权限失败: ${e.message}")
            }
        } else {
            vm.showToast("已取消授权")
        }
    }

    val safRequest by _safRequestState.collectAsState()
    LaunchedEffect(safRequest.active) {
        if (safRequest.active) {
            vm.dismissTermuxSafRequest()
            safLauncher.launch(null)
        }
    }

    // 启动后检查是否连续崩溃过；健康运行 20 秒即视为正常启动
    LaunchedEffect(Unit) {
        vm.checkSafeModeOnLaunch()
        vm.runRecycleAutoPurge()
        delay(20_000)
        com.ertyu.engine.CrashGuard.markHealthy(context.applicationContext)
    }

    // ================== 全局弹窗 ==================
    AppDialogs(vm)
    SafeModeDialog(vm)
    DragMoveConfirmDialog(vm)
    CryptoDialog(vm)
    UpdateDownloadDialog(vm)
    SplitDialog(vm)
    CrashPromptDialog(vm)
    EncodingSaveDialog(vm)
    BatchTimeDialog(vm)
    CaseConvertDialog(vm)
    TargetPickerDialog(vm)
    MultiTargetCopyDialog(vm)
    FileLockDialog(vm)
    SmaliEditDialog(vm)
    DeobfDialog(vm)
    UtilityDialogs(vm)

    // ================== 页面路由 ==================
    when {
        ThemeGalleryHolder.visible.collectAsState().value -> {
            BackHandler { ThemeGalleryHolder.visible.value = false }
            ThemeGalleryScreen(vm)
        }
        HistoryCleanupHolder.visible.collectAsState().value -> {
            BackHandler { HistoryCleanupHolder.visible.value = false }
            HistoryCleanupScreen(vm)
        }
        RecentFilesHolder.visible.collectAsState().value -> {
            BackHandler { vm.closeRecentFiles() }
            RecentFilesScreen(vm)
        }
        DirTreeHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeDirTree() }
            DirTreeScreen(vm)
        }
        StorageOverviewHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeStorageOverview() }
            StorageOverviewScreen(vm)
        }
        TtsHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeTts() }
            TtsScreen(vm)
        }
        com.ertyu.model.MemoryMonitorHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeMemoryMonitor() }
            MemoryMonitorScreen(vm)
        }
        com.ertyu.model.SafManagerHolder.visible.collectAsState().value -> {
            BackHandler { com.ertyu.model.SafManagerHolder.visible.value = false }
            SafManagerScreen(vm)
        }
        com.ertyu.model.RemoteManagerHolder.visible.collectAsState().value -> {
            BackHandler { vm.closeRemoteManager() }
            RemoteManagerScreen(vm)
        }
        com.ertyu.model.OperationHistoryHolder.visible.collectAsState().value -> {
            BackHandler { vm.closeOperationHistory() }
            OperationHistoryScreen(vm)
        }
        com.ertyu.model.ExternalStorageHolder.visible.collectAsState().value -> {
            BackHandler { vm.closeExternalStorage() }
            ExternalStorageScreen(vm)
        }
        com.ertyu.model.MediaLibraryHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeMediaLibrary() }
            MediaLibraryScreen(vm)
        }
        com.ertyu.model.OfficePreviewHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeOfficePreview() }
            OfficePreviewScreen(vm)
        }
        com.ertyu.model.LargeTextHolder.state.collectAsState().value.visible -> {
            BackHandler { vm.closeLargeTextPreview() }
            LargeTextPreviewScreen(vm)
        }
        com.ertyu.model.LargeTextEditorHolder.state.collectAsState().value.visible -> {
            LargeTextEditorScreen(vm)
        }
        com.ertyu.model.BigTextEditHolder.state.collectAsState().value.visible -> {
            BigTextEditorScreen(vm)
        }
        ConnectionManagerHolder.visible.collectAsState().value -> {
            BackHandler { vm.closeConnectionManager() }
            ConnectionManagerScreen(vm)
        }
        AppLockHolder.state.collectAsState().value.locked -> {
            AppLockScreen(vm)
        }
        // --- 优先级最高的全屏工具类 ---
        editor.isOpen -> {
            BackHandler { vm.closeEditor() }
            EditorScreen(vm)
        }
        com.ertyu.model.WebPageHolder.state.collectAsState().value.visible -> {
            WebPageScreen(vm)
        }
        imageViewer.isOpen -> {
            BackHandler { vm.closeImageViewer() }
            ImageViewerScreen(vm)
        }
        contentSearchState.isSearching || contentSearchState.results.isNotEmpty() -> {
            BackHandler { vm.closeContentSearch() }
            ContentSearchScreen(vm, java.io.File("/storage/emulated/0"))
        }
        duplicateScanState.isScanning || duplicateScanState.groups.isNotEmpty() -> {
            BackHandler { vm.closeDuplicateScan() }
            DuplicateScanScreen(vm, java.io.File("/storage/emulated/0"))
        }
        similarImageState.isScanning || similarImageState.groups.isNotEmpty() -> {
            BackHandler { vm.closeSimilarImageScan() }
            SimilarImageScreen(vm, java.io.File("/storage/emulated/0"))
        }
        galleryState.visible -> {
            GalleryScreen(vm)
        }
        hexViewerState.visible -> {
            BackHandler { vm.closeHexViewer() }
            HexViewerScreen(vm)
        }
        sqliteState.visible -> {
            SqliteViewerScreen(vm)
        }
        fontState.visible -> {
            FontPreviewScreen(vm)
        }
        signerState.visible -> {
            BackHandler { vm.closeApkSigner() }
            ApkSignerScreen(vm)
        }
        dexViewerState.visible -> {
            BackHandler {
                if (dexViewerState.selectedClass != null) {
                    vm.closeSmaliClass()
                } else {
                    vm.closeDexViewer()
                }
            }
            DexViewerScreen(vm)
        }
        diffState.visible -> {
            BackHandler { vm.closeDiff() }
            DiffScreen(vm)
        }
        com.ertyu.model.QrCodeHolder.state.collectAsState().value.visible -> {
            QrCodeScreen(vm)
        }
        archiveViewerState.visible -> {
            BackHandler { vm.closeArchiveViewer() }
            ArchiveViewerScreen(vm)
        }
        com.ertyu.model.ArchiveTextEditHolder.state.collectAsState().value.visible -> {
            ArchiveTextEditScreen(vm)
        }
        videoPlayerState.visible -> {
            VideoPlayerScreen(vm)
        }
        audioPlayerState.visible -> {
            AudioPlayerScreen(vm)
        }
        webDavClientState.visible -> {
            BackHandler { vm.closeWebDavClient() }
            WebDavClientScreen(vm)
        }
        webDavState.isRunning || webDavState.sharePath.isNotEmpty() -> {
            BackHandler {
                if (webDavState.isRunning) vm.stopWebDav()
                vm.closeWebDav()
            }
            WebDavScreen(vm)
        }
        networkState.visible -> {
            BackHandler { vm.closeNetworkShare() }
            NetworkShareScreen(vm)
        }
        searchState.visible -> {
            BackHandler { vm.closeSearch() }
            SearchScreen(vm)
        }
        apkState.visible -> {
            BackHandler { vm.closeApkInfo() }
            ApkInfoScreen(vm)
        }
        apkBrowserState.visible -> {
            BackHandler { vm.closeApkBrowser() }
            ApkBrowserScreen(vm)
        }
        bookmarkState.visible -> {
            BackHandler { vm.closeBookmarkPanel() }
            BookmarkScreen(vm)
        }
        installedAppsState.visible -> {
            BackHandler { vm.closeInstalledApps() }
            InstalledAppsScreen(vm)
        }
        
        // --- 新增：日志查看器 ---
        logState.visible -> {
            BackHandler { vm.closeLogViewer() }
            LogViewerScreenFixed(vm)
        }
        
        manifestState.visible -> {
            BackHandler { vm.closeManifestViewer() }
            ManifestViewerScreen(vm)
        }
        taskCenterVisible -> {
            BackHandler { vm.closeTaskCenter() }
            TaskCenterScreen(vm)
        }
        lanScanState.visible -> {
            BackHandler { vm.closeLanScan() }
            LanScanScreen(vm)
        }
        com.ertyu.model.P2pTransferHolder.state.collectAsState().value.visible -> {
            P2pTransferScreen(vm)
        }
        batchInstallState.visible -> {
            BackHandler { vm.closeBatchInstall() }
            BatchInstallScreen(vm)
        }
        sftpState.visible -> {
            BackHandler { vm.closeSftp() }
            SftpScreen(vm)
        }
        ftpState.visible -> {
            BackHandler { vm.closeFtp() }
            FtpScreen(vm)
        }
        batchChecksumState.visible -> {
            BackHandler { vm.closeBatchChecksum() }
            BatchChecksumScreen(vm)
        }
        dirCompareState.visible -> {
            BackHandler { vm.closeDirCompare() }
            DirCompareScreen(vm)
        }
        hiddenExtVisible -> {
            HiddenExtScreen(vm)
        }
        pdfState.visible -> {
            BackHandler { vm.closePdf() }
            PdfViewerScreen(vm)
        }
        clipHistoryVisible -> {
            BackHandler { vm.closeClipboardHistory() }
            ClipboardHistoryScreen(vm)
        }
        dexTool.tool.isNotBlank() -> {
            BackHandler { vm.closeDexTool() }
            DexAnalysisScreen(vm)
        }
        tagOverview.visible -> {
            BackHandler { vm.closeTagOverview() }
            TagOverviewScreen(vm)
        }
        cleanupTool.isNotBlank() -> {
            BackHandler { CleanupToolsHolder.tool.value = "" }
            CleanupToolsScreen(vm)
        }
        extrasTool.isNotBlank() -> {
            BackHandler { ExtrasToolsHolder.tool.value = "" }
            ExtrasToolsScreen(vm)
        }
        backupState.visible -> {
            BackHandler { vm.closeBackup() }
            BackupScreen(vm)
        }
        treemapState.visible -> {
            BackHandler { vm.exitTreemap() }
            TreemapScreen(vm)
        }
        vaultState.visible -> {
            BackHandler { vm.closeVault() }
            VaultScreen(vm)
        }
        spaceAnalyzerState.visible -> {
            BackHandler { vm.closeSpaceAnalyzer() }
            SpaceAnalyzerScreen(vm)
        }
        recycleBinState.visible -> {
            BackHandler { vm.closeRecycleBin() }
            RecycleBinScreen(vm)
        }
        terminalState.visible -> {
            BackHandler { vm.closeTerminal() }
            TerminalScreen(vm)
        }
        processState.visible -> {
            BackHandler { vm.closeProcessManager() }
            ProcessManagerScreen(vm)
        }
        settingsVisible -> {
            BackHandler { vm.closeSettings() }
            SettingsScreen(vm)
        }
        helpVisible -> {
            BackHandler { vm.closeHelp() }
            HelpScreen(vm)
        }
        
        // --- 新增：关于软件 ---
        aboutVisible -> {
            BackHandler { vm.closeAbout() }
            AboutScreen(vm)
        }
        
        // --- 默认：主文件浏览界面 ---
        else -> {
            // 双击返回键退出：只在主浏览界面生效，2 秒内再按一次才真正退出
            val lastBack = remember { java.util.concurrent.atomic.AtomicLong(0L) }
            val activity = LocalContext.current as? android.app.Activity
            BackHandler {
                val now = System.currentTimeMillis()
                if (now - lastBack.get() < 2000L) {
                    activity?.finish()
                } else {
                    lastBack.set(now)
                    vm.showToast("再按一次返回键退出")
                }
            }
            MainScreen(vm)
        }
    }
}
