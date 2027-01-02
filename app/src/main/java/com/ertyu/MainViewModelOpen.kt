package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.FolderSizeCalculator
import com.ertyu.model.EditorState
import com.ertyu.model.FileItem
import com.ertyu.model.FolderSizeState
import com.ertyu.model.HexViewerState
import com.ertyu.model.ImageViewerState
import com.ertyu.model.ZipPrompt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

private val hexLoadChunk = 64 * 1024
private var hexFile: File? = null

/** 当前 Hex 查看器打开的文件（供编辑入口用） */
fun currentHexFile(): java.io.File? = hexFile
private var hexLoadedBytes = 0

fun MainViewModel.openFile(item: FileItem) {
    if (!item.isDirectory && item.path.isNotBlank() && item.uri.scheme == "file") {
        com.ertyu.engine.RecentFilesStore.add(java.io.File(item.path))
    }
    val ext = item.name.substringAfterLast('.', "").lowercase()
    when {
        ext == "apk" -> openApkInfo(item)
        com.ertyu.model.ArchiveFormat.isArchive(item.name) -> _zipPrompt.value = ZipPrompt(item)
        // 网页文件（含无扩展名的「网页，仅 HTML」MHTML 存档）交给浏览器，不要当文本打开
        com.ertyu.engine.TextFileDetector.webKindByName(item.name) != null -> openWebPage(item)
        !item.isDirectory && item.uri.scheme == "file" &&
            com.ertyu.engine.TextFileDetector.webKind(java.io.File(item.path)) != null -> openWebPage(item)
        ext in TEXT_FILE_EXTS -> openInEditor(item)
        ext in IMAGE_FILE_EXTS -> openInImageViewer(item)
        ext == "pdf" -> openPdf(item)
        com.ertyu.engine.OfficeTextExtractor.supports(item.name) -> openOfficePreview(item)
        com.ertyu.engine.OfficeDocExts.isOfficeDoc(item.name) -> showOpenWith(item)
        // Termux 配置文件 / 无扩展名脚本等：已知文本名或内容探测为文本时直接用编辑器打开
        !item.isDirectory && item.uri.scheme == "file" &&
            (com.ertyu.engine.TextFileDetector.knownText(item.name, false) ||
                (com.ertyu.engine.TextFileDetector.looksLikeText(item.name, false) &&
                    com.ertyu.engine.TextFileDetector.isProbablyText(java.io.File(item.path)))) -> openInEditor(item)
    }
}

fun MainViewModel.openInEditor(item: FileItem) {
    // 大文件整读进编辑器会让 Compose 文本控件 OOM：超过 2MB 改为只读预览前 512KB
    val size = if (item.size > 0) item.size
    else if (item.uri.scheme == "file") runCatching { java.io.File(item.path).length() }.getOrDefault(0L)
    else 0L
    if (size > LARGE_TEXT_EDIT_LIMIT) {
        if (item.uri.scheme == "file") {
            if (size <= LARGE_TEXT_EDITOR_MAX) openLargeTextEditor(item)
            else openBigTextEditor(item)
        } else {
            openLargeTextPreview(item)
        }
        return
    }
    syncEditorTab()   // 把当前编辑中的文件留作一个标签
    _editor.update {
        it.copy(isOpen = true, uri = item.uri, fileName = item.name, content = "", originalContent = "", isLoading = true, error = null)
    }
    viewModelScope.launch {
        val text = engine.readText(item.uri)
        if (text == com.ertyu.engine.TextCodec.SIZE_LIMIT_MESSAGE) {
            // 列表里拿不到大小（如 SAF），但读取时发现过大：同样转只读预览
            _editor.update { s -> s.copy(isOpen = false, isLoading = false) }
            if (item.uri.scheme == "file") {
                if (java.io.File(item.path).length() <= LARGE_TEXT_EDITOR_MAX) openLargeTextEditor(item)
                else openBigTextEditor(item)
            } else {
                openLargeTextPreview(item)
            }
            return@launch
        }
        _editor.update { s ->
            if (text == null) s.copy(isLoading = false, error = "无法读取文件")
            else s.copy(content = text, originalContent = text, isLoading = false)
        }
        syncEditorTab()   // 注册新打开的标签
    }
}

fun MainViewModel.openInImageViewer(item: FileItem) {
    _imageViewer.update { it.copy(isOpen = true, uri = item.uri, fileName = item.name) }
}

fun MainViewModel.updateEditorContent(text: String) { _editor.update { it.copy(content = text) } }

fun MainViewModel.saveEditor() {
    val s = _editor.value
    val uri = s.uri ?: return
    viewModelScope.launch {
        val ok = engine.writeText(uri, s.content)
        if (ok) _editor.update { it.copy(originalContent = it.content) }
        else _editor.update { it.copy(error = "保存失败") }
    }
}

fun MainViewModel.closeEditor() { _editor.value = EditorState() 
    com.ertyu.model.EditorTabsHolder.tabs.value = emptyList()
    com.ertyu.model.EditorTabsHolder.activeIndex.value = 0
}
fun MainViewModel.closeImageViewer() { _imageViewer.value = ImageViewerState() }

fun MainViewModel.openHexViewer(item: FileItem) {
    val file = item.uri.path?.let(::File) ?: run { _toast.value = "无效路径"; return }
    if (!file.exists() || !file.isFile) { _toast.value = "文件不存在"; return }
    hexFile = file
    hexLoadedBytes = 0
    _hexViewerState.value = HexViewerState(visible = true, filePath = file.absolutePath, fileName = file.name, fileSize = file.length(), isLoading = true)
    loadHexChunk(this)
}

fun MainViewModel.loadMoreHex() {
    if (hexFile == null) return
    _hexViewerState.update { it.copy(isLoading = true) }
    loadHexChunk(this)
}

private fun loadHexChunk(vm: MainViewModel) {
    val file = hexFile ?: return
    vm.viewModelScope.launch {
        try {
            val chunk = withContext(Dispatchers.IO) {
                RandomAccessFile(file, "r").use { raf ->
                    val remaining = (file.length() - hexLoadedBytes).coerceAtMost(hexLoadChunk.toLong())
                    if (remaining <= 0) return@withContext ByteArray(0)
                    raf.seek(hexLoadedBytes.toLong())
                    val buf = ByteArray(remaining.toInt())
                    raf.readFully(buf)
                    buf
                }
            }
            val oldBytes = vm._hexViewerState.value.bytes
            val newBytes = oldBytes + chunk
            hexLoadedBytes += chunk.size
            vm._hexViewerState.update { it.copy(bytes = newBytes, loadedBytes = hexLoadedBytes, isLoading = false, error = null) }
        } catch (e: Exception) {
            vm._hexViewerState.update { it.copy(isLoading = false, error = e.message ?: "读取失败") }
        }
    }
}

fun MainViewModel.closeHexViewer() {
    hexFile = null
    hexLoadedBytes = 0
    _hexViewerState.value = HexViewerState()
}

fun MainViewModel.calculateFolderSize(item: FileItem) {
    folderSizeJob?.cancel()
    val folder = item.uri.path?.let(::File) ?: return
    _folderSizeState.value = FolderSizeState(isCalculating = true)
    folderSizeJob = viewModelScope.launch {
        try {
            val (bytes, count) = FolderSizeCalculator.calculate(folder) { scanned, totalBytes ->
                _folderSizeState.value = FolderSizeState(isCalculating = true, scanned = scanned, totalBytes = totalBytes)
            }
            _folderSizeState.value = FolderSizeState(isCalculating = false, scanned = count, totalBytes = bytes, done = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _folderSizeState.value = FolderSizeState(error = e.message ?: "计算失败")
        }
    }
}

fun MainViewModel.cancelFolderSize() {
    folderSizeJob?.cancel()
    folderSizeJob = null
    _folderSizeState.value = FolderSizeState()
}

fun MainViewModel.resetFolderSize() {
    folderSizeJob?.cancel()
    folderSizeJob = null
    _folderSizeState.value = FolderSizeState()
}

fun MainViewModel.pickFileAndFinish(item: FileItem) {
    pickResult.value = item
}

val pickResult = kotlinx.coroutines.flow.MutableStateFlow<FileItem?>(null)
