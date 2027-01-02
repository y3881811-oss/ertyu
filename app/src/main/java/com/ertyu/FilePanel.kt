package com.ertyu

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.ArchiveFormat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import com.ertyu.model.DragDropHolder
import com.ertyu.model.HiddenExtHolder
import com.ertyu.model.ItemSizeHolder
import com.ertyu.ui.CompressOptionsDialog
import com.ertyu.ui.ExtractOptionsDialog
import com.ertyu.ui.FileConflictDialog
import com.ertyu.ui.SelectionActionSheet
import kotlinx.coroutines.launch

private val VIDEO_EXTS = setOf("mp4", "mkv", "avi", "mov", "webm", "flv", "3gp", "m4v", "ts")
private val AUDIO_EXTS = setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "wma")
private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")
private val SPLIT_APK_EXTS = setOf("apks", "xapk", "apkm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePanel(
    isLeft: Boolean,
    isCompact: Boolean = false,
    dualPanel: Boolean = true,
    vm: MainViewModel,
    onSwitchPanel: (() -> Unit)? = null,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val panelFlow = if (isLeft) vm.leftPanel else vm.rightPanel
    val state by panelFlow.collectAsState()
    val tabs by (if (isLeft) TabManager.leftTabList else TabManager.rightTabList).collectAsState()
    val activeTabIndex by (if (isLeft) TabManager.leftActiveIndex else TabManager.rightActiveIndex).collectAsState()
    val settings by vm.settingsState.collectAsState()
    val conflictState by vm.fileConflictState.collectAsState()
    val clipboard by vm.fileClipboardState.collectAsState()

    val currentUriStr = state.currentUri?.toString() ?: ""
    val savedUri = FilePanelScrollStore.savedUri(isLeft)
    val isSameDir = currentUriStr.isNotEmpty() && currentUriStr == savedUri
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (isSameDir) FilePanelScrollStore.savedIndex(isLeft) else 0,
        initialFirstVisibleItemScrollOffset = if (isSameDir) FilePanelScrollStore.savedOffset(isLeft) else 0
    )
    val coroutineScope = rememberCoroutineScope()

    var showSelectionSheet by remember { mutableStateOf(false) }
    // 三个点点击：进入编辑模式（选中该项）并弹出文件操作菜单
    val openItemActionSheet: (com.ertyu.model.FileItem) -> Unit = { item ->
        vm.enterSelection(isLeft, item.uriString)
        showSelectionSheet = true
    }
    var pullRefreshing by remember { mutableStateOf(false) }
    // 面板重新加载完成后收起下拉刷新指示器
    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) pullRefreshing = false
    }

    // 👇 文件夹真实大小：订阅全局结果，并随目录变化重新扫描
    val folderSizes by ItemSizeHolder.sizes.collectAsState()
    val folderSizeEnabled by ItemSizeHolder.enabled.collectAsState()

    // 👇 隐藏指定扩展名
    val groupEnabled by com.ertyu.engine.GroupPrefs.enabled.collectAsState()
    val dateGroup by com.ertyu.engine.DateGroupPrefs.enabled.collectAsState()
    val hiddenExts by HiddenExtHolder.exts.collectAsState()
    val hiddenExtEnabled by HiddenExtHolder.enabled.collectAsState()
    val onlyStarred by com.ertyu.engine.FileTagStore.onlyStarred.collectAsState()
    val starredSet by com.ertyu.engine.FileTagStore.starred.collectAsState()
    val pinnedSet by com.ertyu.engine.PinnedFolderStore.pinned.collectAsState()
    val panelFilter by com.ertyu.model.PanelFilterHolder.flow(isLeft).collectAsState()
    var filterExpanded by remember { mutableStateOf(false) }
    val showFilterBar = filterExpanded || panelFilter.isNotBlank()
    val shownItems = remember(state.items, hiddenExts, hiddenExtEnabled, onlyStarred, starredSet, pinnedSet, panelFilter) {
        state.items.filter { item ->
            (!onlyStarred || starredSet.contains(item.path)) &&
                (item.isDirectory || !HiddenExtHolder.isHidden(item.name)) &&
                (panelFilter.isBlank() || item.name.contains(panelFilter, ignoreCase = true))
        }.let { list ->
            // 置顶文件夹：只对当前目录的直接子项生效
            val parent = state.currentUri?.path?.trimEnd('/') ?: ""
            val pinned = list.filter { pinnedSet.contains(parent + "/" + it.name) }
            val rest = list.filterNot { pinnedSet.contains(parent + "/" + it.name) }
            pinned + rest
        }
    }
    val hiddenCount = state.items.size - shownItems.size

    // 按大小排序时，目录大小是异步算出来的：算完重新排一次
    LaunchedEffect(folderSizes.size) {
        if (state.sortMode == com.ertyu.model.SortMode.SIZE_ASC ||
            state.sortMode == com.ertyu.model.SortMode.SIZE_DESC
        ) {
            vm.setSortMode(isLeft, state.sortMode)
        }
    }
    LaunchedEffect(state.items, currentUriStr, folderSizeEnabled) {
        vm.startVisibleFolderSizeScan(state.items)
    }

    // 返回键拦截：优先关闭底部弹窗 -> 其次退出多选
    BackHandler(enabled = showSelectionSheet || state.isSelectionMode) {
        if (showSelectionSheet) {
            showSelectionSheet = false
        } else if (state.isSelectionMode) {
            vm.clearSelection(isLeft)
        }
    }

    val syncScroll by com.ertyu.model.SyncScrollState.enabled.collectAsState()
    LaunchedEffect(listState, currentUriStr, syncScroll, shownItems.size) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (idx, offset) ->
                if (currentUriStr.isNotEmpty()) FilePanelScrollStore.save(isLeft, currentUriStr, idx, offset)
                if (syncScroll && com.ertyu.model.SyncScrollBus.driverIsLeft == isLeft) {
                    val max = (shownItems.size - 1).coerceAtLeast(0)
                    com.ertyu.model.SyncScrollBus.ratio = if (max > 0) idx.toFloat() / max else 0f
                }
            }
    }
    // 跟随另一侧滚动
    LaunchedEffect(syncScroll, shownItems.size) {
        if (!syncScroll) return@LaunchedEffect
        snapshotFlow { com.ertyu.model.SyncScrollBus.driverIsLeft to com.ertyu.model.SyncScrollBus.ratio }
            .collect { (driver, ratio) ->
                if (driver != isLeft && shownItems.isNotEmpty()) {
                    val target = (ratio * (shownItems.size - 1)).toInt().coerceIn(0, shownItems.size - 1)
                    if (listState.firstVisibleItemIndex != target && target >= 0) {
                        com.ertyu.model.SyncScrollBus.driverIsLeft = isLeft
                        listState.scrollToItem(target)
                        com.ertyu.model.SyncScrollBus.driverIsLeft = driver
                    }
                }
            }
    }

    val dragState by DragDropHolder.state.collectAsState()
    val isDropTarget = if (isLeft) dragState.hoverLeft else dragState.hoverRight

    Column(
        modifier = modifier
            .fillMaxHeight()
            .onGloballyPositioned { DragDropHolder.setBounds(isLeft, it.boundsInWindow()) }
            .background(
                if (dragState.active && isDropTarget) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                } else {
                    Color.Transparent
                }
            )
            // 双指左右滑动切换面板（单面板模式下很顺手）
            .pointerInput(onSwitchPanel) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var twoFingers = false
                    var dx = 0f
                    var lastX = 0f
                    var first = true
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) twoFingers = true
                        val x = pressed.first().position.x
                        if (first) {
                            lastX = x
                            first = false
                        } else {
                            dx += x - lastX
                            lastX = x
                        }
                    }
                    if (twoFingers && kotlin.math.abs(dx) > 90f) onSwitchPanel?.invoke()
                }
            }
    ) {
        
        // 顶部路径栏
        FileToolbar(
            isLeft = isLeft,
            isCompact = isCompact,
            vm = vm,
            isGridMode = settings.isGridMode,
            onToggleGrid = { vm.toggleGridMode() },
            path = state.currentUri?.path ?: "未选择目录",
            canGoUp = state.canGoUp,
            showHidden = state.showHidden,
            showSwitch = onSwitchPanel != null,
            onSwitchPanel = { onSwitchPanel?.invoke() },
            onOpenDrawer = onOpenDrawer,
            onToggleFilter = {
                if (panelFilter.isNotBlank()) {
                    com.ertyu.model.PanelFilterHolder.clear(isLeft)
                    filterExpanded = false
                } else {
                    filterExpanded = !filterExpanded
                }
            },
            filterActive = panelFilter.isNotBlank() || filterExpanded
        )
        // 标签页栏：切换 / 新建 / 关闭标签
        FileTabBar(
            isLeft = isLeft,
            tabs = tabs,
            activeIndex = activeTabIndex,
            currentState = state,
            vm = vm
        )
        // 当前目录就地过滤条（默认收起，点工具栏「过滤」展开；有筛选词时保持显示）
        if (showFilterBar) {
            androidx.compose.material3.OutlinedTextField(
                value = panelFilter,
                onValueChange = { com.ertyu.model.PanelFilterHolder.set(isLeft, it) },
                label = { Text("过滤当前目录（${shownItems.size}/${state.items.size}）") },
                singleLine = true,
                leadingIcon = {
                    androidx.compose.material3.IconButton(onClick = {
                        com.ertyu.model.PanelFilterHolder.clear(isLeft)
                        filterExpanded = false
                    }) {
                        androidx.compose.material3.Icon(
                            Icons.Default.Close,
                            contentDescription = "清除并收起过滤"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                textStyle = MaterialTheme.typography.bodySmall
            )
        }
        HorizontalDivider()

        // 选中项实时统计（多选模式）
        if (state.isSelectionMode) {
            val selItems = state.items.filter { it.uriString in state.selectedUris }
            val selBytes = selItems.filter { !it.isDirectory }.sumOf { it.size }
            val selDirs = selItems.count { it.isDirectory }
            Row(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "已选 ${selItems.size} 项 · 文件 ${ItemSizeEngine.format(selBytes)}${
                        if (selDirs > 0) " · 文件夹 $selDirs" else ""
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (hiddenCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { HiddenExtHolder.visible.value = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "已隐藏 $hiddenCount 项（点此管理类型）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = pullRefreshing,
            onRefresh = {
                pullRefreshing = true
                vm.refresh(isLeft)
            },
            modifier = Modifier.weight(1f)
        ) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("错误: ${state.error}") }
                shownItems.isEmpty() -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("这个文件夹是空的", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "可以从另一个面板复制/移动文件过来，或用左下角按钮新建文件夹",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                settings.isGridMode -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 80.dp, start = 4.dp, end = 4.dp)
                    ) {
                        gridItems(items = shownItems, key = { it.uriString }, contentType = { "file_grid" }) { item ->
                            FileGridItem(
                                item = item,
                                isSelected = { state.selectedUris.contains(item.uriString) },
                                onClick = { handleItemClick(isLeft, item, state, vm) },
                                onLongClick = {
                                    if (!state.isSelectionMode) {
                                        vm.enterSelection(isLeft, item.uriString)
                                    } else if (item.uriString in state.selectedUris) {
                                        showSelectionSheet = true
                                    } else {
                                        vm.toggleSelection(isLeft, item.uriString)
                                    }
                                }
                            )
                        }
                    }
                }
                dateGroup -> {
                    DateGroupedFileList(
                        state = state,
                        items = shownItems,
                        folderSizeOf = { item ->
                            if (folderSizeEnabled && item.isDirectory) {
                                folderSizes[item.path]?.let { ItemSizeEngine.format(it) }
                            } else null
                        },
                        onClick = { handleItemClick(isLeft, it, state, vm) },
                        onLongClick = { item ->
                            if (!state.isSelectionMode) {
                                vm.enterSelection(isLeft, item.uriString)
                            } else if (item.uriString in state.selectedUris) {
                                showSelectionSheet = true
                            } else {
                                vm.toggleSelection(isLeft, item.uriString)
                            }
                        },
                        onMoreClick = { openItemActionSheet(it) }
                    )
                }
                groupEnabled -> {
                    GroupedFileList(
                        state = state,
                        items = shownItems,
                        folderSizeOf = { item ->
                            if (folderSizeEnabled && item.isDirectory) {
                                folderSizes[item.path]?.let { ItemSizeEngine.format(it) }
                            } else null
                        },
                        onClick = { handleItemClick(isLeft, it, state, vm) },
                        onLongClick = { item ->
                            if (!state.isSelectionMode) {
                                vm.enterSelection(isLeft, item.uriString)
                            } else if (item.uriString in state.selectedUris) {
                                showSelectionSheet = true
                            } else {
                                vm.toggleSelection(isLeft, item.uriString)
                            }
                        },
                        onMoreClick = { openItemActionSheet(it) }
                    )
                }
                else -> {
                    val swipeNav by com.ertyu.engine.SwipeNavPrefs.enabled.collectAsState()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (swipeNav && !state.isSelectionMode) Modifier.pointerInput(isLeft) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var totalX = 0f
                                        var totalY = 0f
                                        do {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull() ?: break
                                            totalX += change.position.x - change.previousPosition.x
                                            totalY += change.position.y - change.previousPosition.y
                                        } while (event.changes.any { it.pressed })
                                        if (kotlin.math.abs(totalX) > 150f && kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.5f) {
                                            if (totalX > 0f) vm.goUp(isLeft)
                                            else shownItems.firstOrNull { it.isDirectory }?.let { vm.openDirectory(isLeft, it.uri) }
                                        }
                                    }
                                } else Modifier
                            ),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 80.dp)
                    ) {
                        items(items = shownItems, key = { it.uriString }, contentType = { "file_list" }) { item ->
                            FileRow(
                                item = item,
                                isSelected = { state.selectedUris.contains(item.uriString) },
                                isSelectionMode = state.isSelectionMode,
                                dragFromLeft = isLeft,
                                folderSizeText = if (folderSizeEnabled && item.isDirectory) {
                                    folderSizes[item.path]?.let { ItemSizeEngine.format(it) }
                                } else null,
                                onClick = { handleItemClick(isLeft, item, state, vm) },
                                onLongClick = {
                                    if (!state.isSelectionMode) {
                                        vm.enterSelection(isLeft, item.uriString)
                                    } else if (item.uriString in state.selectedUris) {
                                        showSelectionSheet = true
                                    } else {
                                        vm.toggleSelection(isLeft, item.uriString)
                                    }
                                },
                                onMoreClick = { openItemActionSheet(item) }
                            )
                        }
                    }
                }
            }

            if (!isCompact && !state.isSelectionMode) {
                FileActionDock(
                    isLeft = isLeft,
                    vm = vm,
                    onScrollToTop = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // ================== 底部多选菜单 ==================
        val selectedItems = state.items.filter { it.uriString in state.selectedUris }
        SelectionActionSheet(
            visible = showSelectionSheet,
            selectedItems = selectedItems,
            defaultUseTrash = settings.useRecycleBin,
            hasClipboardItems = !clipboard.isEmpty,
            dualPanel = dualPanel,
            onDismiss = { showSelectionSheet = false },
            onSelectAll = { vm.selectAll(isLeft) },
            onInvertSelection = { vm.invertSelection(isLeft) },
            onCopyToClipboard = { vm.copyToClipboard(isLeft) },
            onCutToClipboard = { vm.cutToClipboard(isLeft) },
            onPaste = { vm.pasteFromClipboard(isLeft) },
            onCopyToOther = { vm.batchCopy(isLeft) },
            onMoveToOther = { vm.batchMove(isLeft) },
            onDelete = { useTrash -> vm.batchDelete(isLeft, useTrash) },
            onCompress = { items -> vm.openCompressOptions(items, isLeft) },     // 触发压缩弹窗
            onBatchRename = { vm.openBatchRename(isLeft) },
            onInstallApk = { item -> vm.installApk(item) },
            onBrowseApk = { item -> vm.openApkBrowser(isLeft, item) },
            onExtractArchive = { items -> vm.openExtractOptions(items, isLeft) }, // 触发解压弹窗
            onBatchChecksum = { items -> vm.openBatchChecksum(items) },
            onImportToVault = { items -> vm.requestImportToVault(items) },
            onEditPermission = { item -> vm.openPermissionDialog(item) },
            onToggleStar = { items -> vm.toggleStar(items) },
            onBatchImage = { items -> vm.openBatchImage(items) },
            onEditAudioTag = { item -> vm.openAudioTag(item) },
            onOpenWith = { item -> vm.showOpenWith(item) },
            onShare = { items -> vm.shareFiles(items) },
            onTestArchive = { item -> vm.testArchive(item) },
            onTogglePinned = { item -> vm.togglePinned(item) },
            onEditTime = { item -> vm.openTimeStampEditor(item) },
            onQuickCrypto = { item -> vm.openCrypto(isLeft, item) },
            onBatchTime = { items -> vm.openBatchTime(items) },
            onCaseConvert = { items -> com.ertyu.model.CaseConvertHolder.request.value = items },
            onPickTargetCopy = { items ->
                com.ertyu.model.TargetPickerHolder.sourceUris = items.map { it.uriString }
                vm.openTargetPicker("copy", "复制到指定文件夹")
            },
            onPickTargetCopyMulti = { items ->
                vm.openMultiTargetCopy(items.map { it.uriString })
            },
            onLockItems = { items ->
                vm.requestSetFileLock(items.mapNotNull { it.uri.path })
            },
            onUnlockItems = { items ->
                vm.requestRemoveFileLock(items.mapNotNull { it.uri.path })
            },
            onPickTargetMove = { items ->
                com.ertyu.model.TargetPickerHolder.sourceUris = items.map { it.uriString }
                vm.openTargetPicker("move", "移动到指定文件夹")
            },
            onLinkInfo = { item -> vm.showLinkInfo(item) },
            onColorLabel = { items -> com.ertyu.model.ColorPickerHolder.items.value = items; vm.showToast("请在弹窗里选颜色") },
            onRepairZip = { item -> vm.repairZip(item) },
            onWatermark = { items -> vm.openWatermark(items) },
            onBatchExtractEach = { items -> vm.batchExtractEach(items) },
            onShowProperties = { item -> vm.openFileProperties(item) },
            onCreateLink = { item -> vm.openLinkDialog(item) },
            onCompressSplit = { items -> vm.openCompressSplit(items) },
            onEditNote = { item -> vm.openNote(item) },
            onFolderTemplate = { left -> vm.openFolderTemplate(left) },
            onSelectByType = { left -> vm.openSelectByType(left) },
            onBatchExtractPwd = { items -> vm.openBatchExtractWithPassword(items) },
            onMoveTo = { left, items -> vm.openMoveTo(left, items) },
            onQuickPreview = { item -> vm.openQuickPreview(item) },
            onImageStitch = { items -> vm.openImageStitch(items) },
            onBatchInstall = { items -> vm.openBatchInstall(items) },
            onViewManifest = { item -> vm.openManifestViewer(item) },
            onSplit = { item -> vm.openSplitDialog(item) },
            onMerge = { item -> vm.openMergeDialog(item) },
            onOpenInEditor = { item -> vm.openInEditor(item) }
        )

        // ================== 挂载新弹窗 ==================
        FileConflictDialog(state = conflictState, onDismiss = { vm.clearConflictState() })
        BatchMkdirDialog(vm)
        BatchNewFileDialog(vm)
        PermissionDialog(vm)
        BatchImageDialog(vm)
        AudioTagDialog(vm)
        TestResultDialog(vm)
        UrlDownloadDialog(vm)
        OpenWithDialog(vm)
        TimeEditDialog(vm)
        ColorLabelDialog(vm)
        WatermarkDialog(vm)
        FilePropsDialog(vm)
        LinkDialog(vm)
        CompressSplitDialog(vm)
        NoteDialog(vm)
        FolderTemplateDialog(vm)
        FileTemplateDialog(vm)
        SelectByTypeDialog(vm)
        BatchExtractPwdDialog(vm)
        MoveToDialog(vm)
        QuickPreviewDialog(vm)
        ImageStitchDialog(vm)
        ExtractOptionsDialog(vm)
        CompressOptionsDialog(vm)
    }
}

private fun handleItemClick(
    isLeft: Boolean,
    item: com.ertyu.model.FileItem,
    state: com.ertyu.model.PanelState,
    vm: MainViewModel,
    alreadyUnlocked: Boolean = false
) {
    if (state.isSelectionMode) {
        vm.handleSelectionClick(isLeft, item)
        return
    }
    // 文件/文件夹锁：未解锁则先弹密码框，验证成功后重新进入本函数
    val lockPath = item.uri.path
    if (!alreadyUnlocked && lockPath != null && vm.isFileLocked(lockPath)) {
        vm.requestFileUnlock(lockPath) { handleItemClick(isLeft, item, state, vm, alreadyUnlocked = true) }
        return
    }
    if (item.isDirectory) {
        FilePanelScrollStore.save(isLeft, "", 0, 0)
        vm.openDirectory(isLeft, item.uri)
        return
    }
    // 文件选择器模式：点击文件直接回传
    if (com.ertyu.model.PickerState.active.value && !item.isDirectory) {
        vm.pickFileAndFinish(item)
        return
    }
    // 网络位置里的文件：先下载到缓存再按本地方式打开
    if (com.ertyu.engine.RemoteFileEngine.isRemote(item.uri)) {
        vm.openRemoteItem(item)
        return
    }
    val ext = item.name.substringAfterLast('.', "").lowercase()
    when {
        ext in SPLIT_APK_EXTS -> vm.installApk(item)
        ext == "apk" -> vm.openFile(item)
        ArchiveFormat.isArchive(item.name) -> vm.openArchiveViewer(isLeft, item)
        ext in VIDEO_EXTS -> vm.openVideoPlayer(item)
        ext in AUDIO_EXTS -> vm.openAudioPlayer(item)
        ext in IMAGE_EXTS -> vm.openGallery(isLeft, item)
        ext == "db" || ext == "sqlite" -> vm.openSqlite(item)
        ext == "ttf" || ext == "otf" -> vm.openFontPreview(item)
        else -> vm.openFile(item)
    }
}
