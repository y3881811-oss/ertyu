package com.ertyu.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ertyu.model.ArchiveFormat
import com.ertyu.model.FileItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionActionSheet(
    visible: Boolean,
    selectedItems: List<FileItem>,
    defaultUseTrash: Boolean,
    hasClipboardItems: Boolean,
    dualPanel: Boolean = true,
    onDismiss: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onCopyToClipboard: () -> Unit,
    onCutToClipboard: () -> Unit,
    onPaste: () -> Unit,
    onCopyToOther: () -> Unit,
    onMoveToOther: () -> Unit,
    onDelete: (Boolean) -> Unit,
    onCompress: (List<FileItem>) -> Unit,         // 👈 改成传 List
    onBatchRename: () -> Unit,
    onInstallApk: ((FileItem) -> Unit)? = null,
    onBrowseApk: ((FileItem) -> Unit)? = null,
    onExtractArchive: ((List<FileItem>) -> Unit)? = null, // 👈 改成传 List
    onBatchChecksum: ((List<FileItem>) -> Unit)? = null,
    onImportToVault: ((List<FileItem>) -> Unit)? = null,
    onEditPermission: ((FileItem) -> Unit)? = null,
    onToggleStar: ((List<FileItem>) -> Unit)? = null,
    onBatchImage: ((List<FileItem>) -> Unit)? = null,
    onEditAudioTag: ((FileItem) -> Unit)? = null,
    onOpenWith: ((FileItem) -> Unit)? = null,
    onShare: ((List<FileItem>) -> Unit)? = null,
    onTestArchive: ((FileItem) -> Unit)? = null,
    onTogglePinned: ((FileItem) -> Unit)? = null,
    onEditTime: ((FileItem) -> Unit)? = null,
    onColorLabel: ((List<FileItem>) -> Unit)? = null,
    onQuickCrypto: ((FileItem) -> Unit)? = null,
    onBatchTime: ((List<FileItem>) -> Unit)? = null,
    onCaseConvert: ((List<FileItem>) -> Unit)? = null,
    onPickTargetCopy: ((List<FileItem>) -> Unit)? = null,
    onPickTargetCopyMulti: ((List<FileItem>) -> Unit)? = null,
    onLockItems: ((List<FileItem>) -> Unit)? = null,
    onUnlockItems: ((List<FileItem>) -> Unit)? = null,
    onPickTargetMove: ((List<FileItem>) -> Unit)? = null,
    onLinkInfo: ((FileItem) -> Unit)? = null,
    onRepairZip: ((FileItem) -> Unit)? = null,
    onWatermark: ((List<FileItem>) -> Unit)? = null,
    onBatchExtractEach: ((List<FileItem>) -> Unit)? = null,
    onShowProperties: ((FileItem) -> Unit)? = null,
    onCreateLink: ((FileItem) -> Unit)? = null,
    onCompressSplit: ((List<FileItem>) -> Unit)? = null,
    onEditNote: ((FileItem) -> Unit)? = null,
    onFolderTemplate: ((Boolean) -> Unit)? = null,
    onSelectByType: ((Boolean) -> Unit)? = null,
    onBatchExtractPwd: ((List<FileItem>) -> Unit)? = null,
    onMoveTo: ((Boolean, List<FileItem>) -> Unit)? = null,
    onQuickPreview: ((FileItem) -> Unit)? = null,
    onImageStitch: ((List<FileItem>) -> Unit)? = null,
    onBatchInstall: ((List<FileItem>) -> Unit)? = null,
    onViewManifest: ((FileItem) -> Unit)? = null,
    onSplit: ((FileItem) -> Unit)? = null,
    onMerge: ((FileItem) -> Unit)? = null,
    onOpenInEditor: ((FileItem) -> Unit)? = null
) {
    if (!visible) return

    val context = LocalContext.current

    fun copyText(label: String, text: String) {
        try {
            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            com.ertyu.engine.ClipboardHistory.add(text)
        } catch (_: Exception) {
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var useTrash by remember(defaultUseTrash) { mutableStateOf(defaultUseTrash) }
    
    val isSingle = selectedItems.size == 1
    val singleItem = selectedItems.firstOrNull()
    
    // 判断是否选中了单个 APK 文件
    val isApk = isSingle && singleItem?.name?.endsWith(".apk", ignoreCase = true) == true
    // 判断是否选中了压缩包（单个或多个都支持）
    val hasArchive = selectedItems.any { ArchiveFormat.isArchive(it.name) }
    // 按文件类型/状态控制菜单可见性
    val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic")
    val AUDIO_EXTS = setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "wma", "opus")
    val hasImage = selectedItems.any { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTS }
    val allImages = selectedItems.isNotEmpty() && selectedItems.all { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTS }
    val hasAudio = selectedItems.any { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in AUDIO_EXTS }
    val hasEncrypted = selectedItems.any { it.name.endsWith(".enc", ignoreCase = true) }
    // 选中项是否全部来自网络位置（remote://），网络位置只提供精简菜单
    val allRemote = selectedItems.isNotEmpty() &&
        selectedItems.all { com.ertyu.engine.RemoteFileEngine.isRemote(it.uri) }
    // 文本编辑器入口：已知文本/配置名直接放行，其它（如 Termux 无扩展名启动脚本）做内容探测
    val canEditAsText = isSingle && singleItem != null && !singleItem.isDirectory &&
        run {
            val f = singleItem
            val known = com.ertyu.engine.TextFileDetector.knownText(f.name, false)
            val looks = com.ertyu.engine.TextFileDetector.looksLikeText(f.name, false)
            if (com.ertyu.engine.RemoteFileEngine.isRemote(f.uri)) known || looks
            else known || (looks && com.ertyu.engine.TextFileDetector.isProbablyText(java.io.File(f.path)))
        }

    val sheetState = androidx.compose.material3.rememberBottomSheetState(
        initialValue = androidx.compose.material3.SheetValue.Expanded
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                // 限制为约半屏高度：选项在面板内滚动，滑动时逐个显示
                .fillMaxHeight(0.55f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = if (isSingle) "已选择 1 项" else "已选择 ${selectedItems.size} 项",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))

            if (allRemote) {
                // ================== 网络位置精简菜单 ==================
                SheetItem("复制 (到剪贴板)") { onCopyToClipboard(); onDismiss() }
                SheetItem("剪切 (到剪贴板)") { onCutToClipboard(); onDismiss() }
                if (hasClipboardItems) {
                    SheetItem("粘贴到当前目录", isPrimary = true) { onPaste(); onDismiss() }
                }
                if (dualPanel) {
                    SheetItem("直接复制到对侧") { onCopyToOther(); onDismiss() }
                    SheetItem("直接移动到对侧") { onMoveToOther(); onDismiss() }
                }
                if (isSingle) {
                    SheetItem("重命名") { onBatchRename(); onDismiss() }
                    if (canEditAsText) {
                        onOpenInEditor?.let { cb ->
                            SheetItem("用文本编辑器打开", isPrimary = true) { cb(singleItem); onDismiss() }
                        }
                    }
                }
                SheetItem("复制路径") {
                    copyText("路径", selectedItems.joinToString("\n") { it.path })
                    onDismiss()
                }
                SheetItem("复制文件名") {
                    copyText("文件名", selectedItems.joinToString("\n") { it.name })
                    onDismiss()
                }
                SheetItem("删除", isDanger = true) {
                    useTrash = false
                    showDeleteConfirm = true
                }
            } else {

            // ================== 1. 专属操作 ==================
            if (isApk) {
                onInstallApk?.let {
                    SheetItem("安装应用", isPrimary = true) { it(singleItem); onDismiss() }
                }
                onBrowseApk?.let {
                    SheetItem("浏览内部", isPrimary = true) { it(singleItem); onDismiss() }
                }
                onViewManifest?.let {
                    SheetItem("查看 Manifest / 权限") { it(singleItem); onDismiss() }
                }
                Spacer(Modifier.height(8.dp))
            } else if (hasArchive) {
                // 👇 只要有压缩包，就显示解压
                onCompressSplit?.let { cb ->
                    SheetItem("打包并分卷") { cb(selectedItems); onDismiss() }
                }
                onBatchExtractPwd?.let { cb ->
                    if (selectedItems.size > 1) {
                        SheetItem("批量解压（统一密码）") { cb(selectedItems); onDismiss() }
                    }
                }
                onBatchExtractEach?.let { cb ->
                    if (selectedItems.size > 1) {
                        SheetItem("分别解压到各自目录") { cb(selectedItems); onDismiss() }
                    }
                }
                onExtractArchive?.let {
                    SheetItem("解压文件", isPrimary = true) { it(selectedItems); onDismiss() }
                }
                Spacer(Modifier.height(8.dp))
            }

            // ================== 2. 通用操作 ==================
            onFolderTemplate?.let { cb ->
                SheetItem("按模板新建文件夹") { cb(true); onDismiss() }
            }
            onSelectByType?.let { cb ->
                SheetItem("按类型选择") { cb(true); onDismiss() }
            }
            SheetItem("全选") { onSelectAll(); onDismiss() }
            SheetItem("反选") { onInvertSelection(); onDismiss() }
            
            SheetItem("复制 (到剪贴板)") { onCopyToClipboard(); onDismiss() }
            SheetItem("剪切 (到剪贴板)") { onCutToClipboard(); onDismiss() }
            
            if (hasClipboardItems) {
                SheetItem("粘贴到当前目录", isPrimary = true) { onPaste(); onDismiss() }
            }
            
            if (dualPanel) {
                SheetItem("直接复制到对侧") { onCopyToOther(); onDismiss() }
                SheetItem("直接移动到对侧") { onMoveToOther(); onDismiss() }
            }
            onPickTargetCopy?.let { cb ->
                SheetItem("复制到指定文件夹…") { cb(selectedItems); onDismiss() }
            }
            onPickTargetCopyMulti?.let { cb ->
                SheetItem("批量复制到多个目标…") { cb(selectedItems); onDismiss() }
            }
            onLockItems?.let { cb ->
                SheetItem("锁定（设密码）") { cb(selectedItems); onDismiss() }
            }
            onUnlockItems?.let { cb ->
                SheetItem("解除锁定") { cb(selectedItems); onDismiss() }
            }
            onPickTargetMove?.let { cb ->
                SheetItem("移动到指定文件夹…") { cb(selectedItems); onDismiss() }
            }
            onMoveTo?.let { cb ->
                SheetItem("移动到指定目录…") { cb(true, selectedItems); onDismiss() }
            }
            
            SheetItem("复制路径") {
                copyText("路径", selectedItems.joinToString("\n") { it.path })
                onDismiss()
            }
            SheetItem("复制文件名") {
                copyText("文件名", selectedItems.joinToString("\n") { it.name })
                onDismiss()
            }
            SheetItem("删除", isDanger = true) {
                useTrash = defaultUseTrash
                showDeleteConfirm = true
            }

            // ================== 3. 重命名与压缩 ==================
            if (selectedItems.isNotEmpty()) {
                if (isSingle) {
                    SheetItem("重命名") { onBatchRename(); onDismiss() }
                    // .enc 已是加密产物，不再显示压缩
                    if (!hasEncrypted) {
                        SheetItem("压缩") { onCompress(selectedItems); onDismiss() }
                    }
                } else {
                    SheetItem("批量重命名") { onBatchRename(); onDismiss() }
                    if (!hasEncrypted) {
                        SheetItem("打包压缩") { onCompress(selectedItems); onDismiss() }
                    }
                }
                onShare?.let { cb ->
                    SheetItem("分享文件 (${selectedItems.size})") { cb(selectedItems); onDismiss() }
                }
                onColorLabel?.let { cb ->
                    SheetItem("设置颜色标签") { cb(selectedItems); onDismiss() }
                }
                onBatchTime?.let { cb ->
                    SheetItem("批量修改时间戳") { cb(selectedItems); onDismiss() }
                }
                onCaseConvert?.let { cb ->
                    SheetItem("文件名大小写转换") { cb(selectedItems); onDismiss() }
                }
                onBatchChecksum?.let { cb ->
                    SheetItem("校验哈希 (SHA-256)") { cb(selectedItems); onDismiss() }
                }
                onImageStitch?.let { cb ->
                    if (allImages && selectedItems.size >= 2) {
                        SheetItem("拼接成长图") { cb(selectedItems); onDismiss() }
                    }
                }
                onWatermark?.let { cb ->
                    if (hasImage) {
                        SheetItem("添加图片水印") { cb(selectedItems); onDismiss() }
                    }
                }
                onBatchImage?.let { cb ->
                    if (hasImage) {
                        SheetItem("批量图片处理") { cb(selectedItems); onDismiss() }
                    }
                }
                onToggleStar?.let { cb ->
                    SheetItem("星标 / 取消星标") { cb(selectedItems); onDismiss() }
                }
                onImportToVault?.let { cb ->
                    SheetItem("移入隐私空间") { cb(selectedItems); onDismiss() }
                }
                if (isSingle && singleItem != null) {
                    onQuickPreview?.let { cb ->
                        SheetItem("快速预览") { cb(singleItem); onDismiss() }
                    }
                    if (canEditAsText) {
                        onOpenInEditor?.let { cb ->
                            SheetItem("用文本编辑器打开", isPrimary = true) { cb(singleItem); onDismiss() }
                        }
                    }
                    onEditNote?.let { cb ->
                        SheetItem("备注") { cb(singleItem); onDismiss() }
                    }
                    onCreateLink?.let { cb ->
                        SheetItem("创建硬链接 / 软链接") { cb(singleItem); onDismiss() }
                    }
                    onShowProperties?.let { cb ->
                        SheetItem("文件属性") { cb(singleItem); onDismiss() }
                    }
                    onRepairZip?.let { cb ->
                        if (singleItem.name.endsWith(".zip", true)) {
                            SheetItem("修复这个 ZIP") { cb(singleItem); onDismiss() }
                        }
                    }
                    onOpenWith?.let { cb ->
                        SheetItem("用其他应用打开") { cb(singleItem); onDismiss() }
                    }
                    onTestArchive?.let { cb ->
                        if (hasArchive) {
                            SheetItem("校验压缩包完整性") { cb(singleItem); onDismiss() }
                        }
                    }
                    onTogglePinned?.let { cb ->
                        SheetItem("置顶 / 取消置顶") { cb(singleItem); onDismiss() }
                    }
                    onEditTime?.let { cb ->
                        SheetItem("修改时间戳") { cb(singleItem); onDismiss() }
                    }
                    onQuickCrypto?.let { cb ->
                        SheetItem(
                            if (singleItem.name.endsWith(".enc")) "解密文件" else "加密为 .enc"
                        ) { cb(singleItem); onDismiss() }
                    }
                    onEditAudioTag?.let { cb ->
                        if (hasAudio) {
                            SheetItem("编辑音频标签") { cb(singleItem); onDismiss() }
                        }
                    }
                    onEditPermission?.let { cb ->
                        SheetItem("修改权限 (chmod)") { cb(singleItem); onDismiss() }
                    }
                    onLinkInfo?.let { cb ->
                        SheetItem("链接 / inode 信息") { cb(singleItem); onDismiss() }
                    }
                }
                if (isSingle && singleItem != null && !singleItem.isDirectory) {
                    val target = singleItem
                    onSplit?.let { cb ->
                        SheetItem("分卷…") { cb(target); onDismiss() }
                    }
                    if (com.ertyu.engine.SplitEngine.isPart(target.name)) {
                        onMerge?.let { cb ->
                            SheetItem("合并分卷") { cb(target); onDismiss() }
                        }
                    }
                }
                if (selectedItems.size > 1 && selectedItems.all { it.name.endsWith(".apk", ignoreCase = true) }) {
                    onBatchInstall?.let { cb ->
                        SheetItem("批量安装 (${selectedItems.size})", isPrimary = true) {
                            cb(selectedItems); onDismiss()
                        }
                    }
                }
            }

            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // ================== 删除确认弹窗 ==================
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除文件") },
            text = {
                Column {
                    Text(
                        if (isSingle) "确定删除「${singleItem?.name ?: ""}」吗？"
                        else "确定删除选中的 ${selectedItems.size} 项吗？"
                    )
                    Spacer(Modifier.height(12.dp))
                    if (!allRemote) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { useTrash = !useTrash }
                        ) {
                            Checkbox(checked = useTrash, onCheckedChange = { useTrash = it })
                            Spacer(Modifier.width(4.dp))
                            Text("移入回收站")
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    if (useTrash) {
                        Text("文件会先放入回收站，可后续恢复", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } else if (allRemote) {
                        Text("网络位置中的文件会被直接删除，无法恢复", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    } else {
                        Text("警告：文件将被彻底删除，此操作不可撤销！", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(useTrash)
                    onDismiss()
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun SheetItem(text: String, isDanger: Boolean = false, isPrimary: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                isDanger -> MaterialTheme.colorScheme.error
                isPrimary -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Normal
        )
    }
}
