package com.ertyu

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.DirectFileEngine
import com.ertyu.engine.FileEngine
import com.ertyu.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

internal val TEXT_FILE_EXTS = setOf("txt", "md", "json", "xml", "kt", "java", "kts", "gradle", "properties", "yml", "yaml", "html", "css", "js", "log", "ini", "conf", "cfg", "sh", "bat")
internal val IMAGE_FILE_EXTS = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")

class MainViewModel(app: Application) : AndroidViewModel(app) {

    // content:// URI（如 Termux Home SAF 授权）自动路由到 SafFileEngine，其它走 base
    internal var engine: FileEngine = com.ertyu.engine.RoutingFileEngine(app, DirectFileEngine())
        set(value) {
            field = if (value is com.ertyu.engine.RoutingFileEngine) value
                    else com.ertyu.engine.RoutingFileEngine(getApplication<Application>(), value)
        }

    // ==================== 面板 / 查看器 ====================
    internal val _leftPanel = MutableStateFlow(PanelState())
    val leftPanel: StateFlow<PanelState> = _leftPanel.asStateFlow()
    internal val _rightPanel = MutableStateFlow(PanelState())
    val rightPanel: StateFlow<PanelState> = _rightPanel.asStateFlow()

    internal val _editor = MutableStateFlow(EditorState())
    val editor: StateFlow<EditorState> = _editor.asStateFlow()
    internal val _imageViewer = MutableStateFlow(ImageViewerState())
    val imageViewer: StateFlow<ImageViewerState> = _imageViewer.asStateFlow()
    internal val _hexViewerState = MutableStateFlow(HexViewerState())
    val hexViewerState: StateFlow<HexViewerState> = _hexViewerState.asStateFlow()

    // ==================== 压缩 ====================
    internal val _zipProgress = MutableStateFlow(ZipProgress())
    val zipProgress: StateFlow<ZipProgress> = _zipProgress.asStateFlow()
    internal val _zipPrompt = MutableStateFlow(ZipPrompt())
    val zipPrompt: StateFlow<ZipPrompt> = _zipPrompt.asStateFlow()
    internal val _compressPromptVisible = MutableStateFlow(false)
    val compressPromptVisible: StateFlow<Boolean> = _compressPromptVisible.asStateFlow()
    internal val _compressPanelIsLeft = MutableStateFlow(true)

    // ==================== 属性 ====================
    internal val _folderSizeState = MutableStateFlow(FolderSizeState())
    val folderSizeState: StateFlow<FolderSizeState> = _folderSizeState.asStateFlow()

    // ==================== 搜索 / 书签 ====================
    internal val _searchState = MutableStateFlow(SearchState())
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()
    internal val _bookmarkPanelState = MutableStateFlow(BookmarkPanelState())
    val bookmarkPanelState: StateFlow<BookmarkPanelState> = _bookmarkPanelState.asStateFlow()

    // ==================== APK ====================
    internal val _apkInfoState = MutableStateFlow(ApkInfoState())
    val apkInfoState: StateFlow<ApkInfoState> = _apkInfoState.asStateFlow()
    internal val _apkBrowserState = MutableStateFlow(ApkBrowserState())
    val apkBrowserState: StateFlow<ApkBrowserState> = _apkBrowserState.asStateFlow()
    internal val _pendingInstall = MutableStateFlow<File?>(null)
    val pendingInstall: StateFlow<File?> = _pendingInstall.asStateFlow()
    internal val _installState = MutableStateFlow(InstallState())
    val installState: StateFlow<InstallState> = _installState.asStateFlow()

    // ==================== 已安装应用 ====================
    internal val _installedAppsState = MutableStateFlow(InstalledAppsState())
    val installedAppsState: StateFlow<InstalledAppsState> = _installedAppsState.asStateFlow()

    // ==================== 设置 ====================
    internal val _settingsState = MutableStateFlow(AppSettings())
    val settingsState: StateFlow<AppSettings> = _settingsState.asStateFlow()
    internal val _settingsVisible = MutableStateFlow(false)
    val settingsVisible: StateFlow<Boolean> = _settingsVisible.asStateFlow()
    internal val _helpVisible = MutableStateFlow(false)
    val helpVisible: StateFlow<Boolean> = _helpVisible.asStateFlow()

    // ==================== 提示 ====================
    internal val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    // ==================== FilePanel 弹窗状态 ====================
    internal val _newFilePrompt = MutableStateFlow(false)
    val newFilePrompt: StateFlow<Boolean> = _newFilePrompt.asStateFlow()
    internal val _newFilePanelIsLeft = MutableStateFlow(true)

    internal val _newFolderDialogVisible = MutableStateFlow(false)
    val newFolderDialogVisible: StateFlow<Boolean> = _newFolderDialogVisible.asStateFlow()
    internal val _newFolderDialogIsLeft = MutableStateFlow(true)
    val newFolderDialogIsLeft: StateFlow<Boolean> = _newFolderDialogIsLeft.asStateFlow()

    internal val _jumpDialogVisible = MutableStateFlow(false)
    val jumpDialogVisible: StateFlow<Boolean> = _jumpDialogVisible.asStateFlow()
    internal val _jumpDialogIsLeft = MutableStateFlow(true)
    val jumpDialogIsLeft: StateFlow<Boolean> = _jumpDialogIsLeft.asStateFlow()

    internal val _sortDialogVisible = MutableStateFlow(false)
    val sortDialogVisible: StateFlow<Boolean> = _sortDialogVisible.asStateFlow()
    internal val _sortDialogIsLeft = MutableStateFlow(true)
    val sortDialogIsLeft: StateFlow<Boolean> = _sortDialogIsLeft.asStateFlow()

    internal val _actionDialogTarget = MutableStateFlow<FileItem?>(null)
    val actionDialogTarget: StateFlow<FileItem?> = _actionDialogTarget.asStateFlow()
    internal val _actionDialogIsLeft = MutableStateFlow(true)
    val actionDialogIsLeft: StateFlow<Boolean> = _actionDialogIsLeft.asStateFlow()

    internal val _infoDialogTarget = MutableStateFlow<FileItem?>(null)
    val infoDialogTarget: StateFlow<FileItem?> = _infoDialogTarget.asStateFlow()

    internal val _renameDialogTarget = MutableStateFlow<FileItem?>(null)
    val renameDialogTarget: StateFlow<FileItem?> = _renameDialogTarget.asStateFlow()
    internal val _renameDialogIsLeft = MutableStateFlow(true)
    val renameDialogIsLeft: StateFlow<Boolean> = _renameDialogIsLeft.asStateFlow()

    internal val _deleteTarget = MutableStateFlow<FileItem?>(null)
    val deleteTarget: StateFlow<FileItem?> = _deleteTarget.asStateFlow()
    internal val _deleteTargetIsLeft = MutableStateFlow(true)
    val deleteTargetIsLeft: StateFlow<Boolean> = _deleteTargetIsLeft.asStateFlow()

    internal val _pendingParseState = MutableStateFlow(PendingParseState())
    val pendingParseState: StateFlow<PendingParseState> = _pendingParseState.asStateFlow()

    internal val _parseProgressState = MutableStateFlow(ParseProgressState())
    val parseProgressState: StateFlow<ParseProgressState> = _parseProgressState.asStateFlow()

    internal val _fileTransferState = MutableStateFlow(FileTransferState())
    val fileTransferState: StateFlow<FileTransferState> = _fileTransferState.asStateFlow()

    // 新增：图片工具状态
    internal val _imageToolTarget = MutableStateFlow<FileItem?>(null)
    val imageToolTarget: StateFlow<FileItem?> = _imageToolTarget.asStateFlow()
    internal val _imageToolProcessing = MutableStateFlow(false)
    val imageToolProcessing: StateFlow<Boolean> = _imageToolProcessing.asStateFlow()

    // ==================== Jobs ====================
    internal var folderSizeJob: Job? = null
    internal var searchJob: Job? = null
    internal var installJob: Job? = null
    internal var appsJob: Job? = null
    internal var apkBrowserSourceIsLeft = true

    internal fun flowOf(isLeft: Boolean) = if (isLeft) _leftPanel else _rightPanel

    // ==================== 初始化 ====================
    fun initDefaultDirs() {
        val root = Uri.fromFile(Environment.getExternalStorageDirectory())
        val saved = com.ertyu.engine.SessionRestoreStore.load(getApplication())
        val leftPath = saved.left?.takeIf { java.io.File(it).isDirectory }
        val rightPath = saved.right?.takeIf { java.io.File(it).isDirectory }
        // 恢复上次的排序模式（ordinal 有效时）
        if (saved.leftSort in SortMode.values().indices) {
            _leftPanel.update { it.copy(sortMode = SortMode.values()[saved.leftSort]) }
        }
        if (saved.rightSort in SortMode.values().indices) {
            _rightPanel.update { it.copy(sortMode = SortMode.values()[saved.rightSort]) }
        }
        openDirectory(true, leftPath?.let { Uri.fromFile(java.io.File(it)) } ?: root)
        viewModelScope.launch {
            delay(150)
            openDirectory(false, rightPath?.let { Uri.fromFile(java.io.File(it)) } ?: root)
        }
    }

    // ==================== 浏览 ====================
    fun openDirectory(isLeft: Boolean, uri: Uri) {
        val flow = flowOf(isLeft)
        flow.update { it.copy(isLoading = true, error = null, selectedUris = emptySet(), isSelectionMode = false, lastSelectedUri = null) }
        viewModelScope.launch {
            try {
                val all = engine.list(uri)
                val parent = engine.getParent(uri)
                flow.update { state ->
                    state.copy(currentUri = uri, rawItems = all, items = process(all, state.sortMode, state.showHidden), isLoading = false, canGoUp = parent != null)
                }
                if (uri.scheme != "content") uri.path?.let { p ->
                    val f = File(p)
                    if (f.isDirectory) {
                        com.ertyu.engine.BookmarkStore.addRecent(getApplication(), f)
                        com.ertyu.engine.SessionRestoreStore.savePath(getApplication(), isLeft, p)
                    }
                }
            } catch (e: Exception) {
                val msg = if (uri.scheme == "content")
                    "无法访问该授权目录（${e.message ?: "provider 不可用"}）。若来自其他 App（如 Termux），请先打开该 App 再重试。"
                else e.message
                flow.update { it.copy(isLoading = false, error = msg) }
            }
        }
    }

    /** 目录的真实大小（来自 ItemSizeHolder，未算出时给 -1 让它排最后） */
    private fun sizeOfDir(item: FileItem): Long =
        com.ertyu.model.ItemSizeHolder.sizes.value[item.path] ?: -1L

    private fun process(raw: List<FileItem>, sort: SortMode, showHidden: Boolean): List<FileItem> {
        var filtered = if (showHidden) raw else raw.filter { !it.name.startsWith(".") }
        // 列表层隐藏系统文件（独立开关，默认关）；与隐藏文件(点开头)逻辑互不干扰
        if (com.ertyu.engine.SystemFileFilter.hide.value) {
            filtered = filtered.filter { !com.ertyu.engine.SystemFileFilter.isSystemName(it.name) }
        }
        val cmp: Comparator<FileItem> = when (sort) {
            SortMode.NAME_ASC -> Comparator { a, b ->
                val d = a.isDirectory.compareTo(b.isDirectory)
                if (d != 0) return@Comparator -d // 目录优先
                if (com.ertyu.engine.NaturalSortPrefs.enabled.value)
                    com.ertyu.engine.NaturalSortPrefs.compare(a.name, b.name)
                else a.name.lowercase().compareTo(b.name.lowercase())
            }
            SortMode.NAME_DESC -> Comparator { a, b ->
                val d = a.isDirectory.compareTo(b.isDirectory)
                if (d != 0) return@Comparator -d
                if (com.ertyu.engine.NaturalSortPrefs.enabled.value)
                    com.ertyu.engine.NaturalSortPrefs.compare(b.name, a.name)
                else b.name.lowercase().compareTo(a.name.lowercase())
            }
            // 目录用已算出的真实大小排序（没算出来的排最后）
            SortMode.SIZE_ASC -> compareBy<FileItem> { !it.isDirectory }
                .thenBy { if (it.isDirectory) sizeOfDir(it) else it.size }
            SortMode.SIZE_DESC -> compareBy<FileItem> { !it.isDirectory }
                .thenByDescending { if (it.isDirectory) sizeOfDir(it) else it.size }
            SortMode.TIME_ASC -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.lastModified }
            SortMode.TIME_DESC -> compareBy<FileItem> { !it.isDirectory }.thenByDescending { it.lastModified }
            SortMode.TYPE_ASC -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.name.substringAfterLast('.', "").lowercase() }
            SortMode.TYPE_DESC -> compareBy<FileItem> { !it.isDirectory }.thenByDescending { it.name.substringAfterLast('.', "").lowercase() }
        }
        return filtered.sortedWith(cmp)
    }

    fun setSortMode(isLeft: Boolean, mode: SortMode) {
        flowOf(isLeft).update { it.copy(sortMode = mode, items = process(it.rawItems, mode, it.showHidden)) }
        com.ertyu.engine.SessionRestoreStore.saveSort(getApplication(), isLeft, mode.ordinal)
    }

    fun setShowHidden(isLeft: Boolean, show: Boolean) {
        flowOf(isLeft).update { it.copy(showHidden = show, items = process(it.rawItems, it.sortMode, show)) }
    }

    /** 列表过滤开关变更后，立即用现有 rawItems 重新过滤两个面板（无需重新读盘） */
    fun applyListFilterChanges() {
        _leftPanel.update { it.copy(items = process(it.rawItems, it.sortMode, it.showHidden)) }
        _rightPanel.update { it.copy(items = process(it.rawItems, it.sortMode, it.showHidden)) }
    }

    fun refresh(isLeft: Boolean) {
        flowOf(isLeft).value.currentUri?.let { uri ->
            // 目录内容变了：让该目录、子目录、祖先目录的大小缓存一起失效
            uri.path?.let { path -> invalidateSizeFor(path) }
            openDirectory(isLeft, uri)
        }
    }

    /** 自动刷新：只更新文件列表，不清空用户的选择和滚动位置 */
    fun refreshQuiet(isLeft: Boolean) {
        val uri = flowOf(isLeft).value.currentUri ?: return
        viewModelScope.launch {
            try {
                val all = engine.list(uri)
                val parent = engine.getParent(uri)
                flowOf(isLeft).update { state ->
                    state.copy(
                        rawItems = all,
                        items = process(all, state.sortMode, state.showHidden),
                        canGoUp = parent != null
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun goUp(isLeft: Boolean) {
        val current = flowOf(isLeft).value.currentUri ?: return
        val parent = engine.getParent(current) ?: return
        openDirectory(isLeft, parent)
    }

    fun clearToast() { _toast.value = null }
}