package com.ertyu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: MainViewModel) {
    val state by vm.editor.collectAsState()

    val undoRedo by com.ertyu.model.UndoRedoHolder.state.collectAsState()
    var showDiscardDialog by remember { mutableStateOf(false) }
    var jumpLineText by remember { mutableStateOf("") }
    val editorState = androidx.compose.foundation.text.input.rememberTextFieldState(state.content)
    var lastEditorText by remember { mutableStateOf(state.content) }

    LaunchedEffect(state.uri?.toString()) {
        vm.resetUndoRedo(state.content)
    }
    // 自动保存：停止输入 N 秒且有改动时保存（N 由设置决定，0 = 关闭）
    val autoSaveDelay by com.ertyu.engine.EditorAutoSavePrefs.delaySeconds.collectAsState()
    LaunchedEffect(state.content, state.isDirty, autoSaveDelay) {
        if (autoSaveDelay > 0 && state.isDirty && !state.isLoading) {
            delay(autoSaveDelay * 1000L)
            if (state.isDirty) vm.saveEditor()
        }
    }
    LaunchedEffect(state.content) {
        if (state.content != lastEditorText) {
            lastEditorText = state.content
            editorState.edit { replace(0, length, state.content) }
        }
    }
    // 输入 -> VM（含撤销记录与光标位置）
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { editorState.text.toString() }.collect { text ->
            if (text != lastEditorText) {
                lastEditorText = text
                vm.updateEditorContent(text)
                vm.recordEditorEdit(text)
            }
        }
    }
    // 光标位置
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { editorState.selection.start }.collect { offset ->
            val safe = offset.coerceIn(0, editorState.text.length)
            vm.updateCursorPosition(lineOfText(editorState.text.toString(), safe), columnOfText(editorState.text.toString(), safe))
        }
    }

    // 多标签栏：>1 个文件时显示
    val tabs by com.ertyu.model.EditorTabsHolder.tabs.collectAsState()
    val activeTab by com.ertyu.model.EditorTabsHolder.activeIndex.collectAsState()
    if (tabs.size > 1) {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp)
        ) {
            tabs.forEachIndexed { i, tab ->
                androidx.compose.material3.FilterChip(
                    selected = i == activeTab,
                    onClick = { vm.switchEditorTab(i) },
                    label = { Text(tab.fileName, maxLines = 1) },
                    trailingIcon = {
                        IconButton(onClick = { vm.closeEditorTab(i) }, modifier = Modifier.size(18.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "关闭标签", modifier = Modifier.size(14.dp))
                        }
                    },
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.fileName + if (state.isDirty) " *" else "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (state.isDirty) showDiscardDialog = true
                        else vm.closeEditor()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { vm.undoEditor { text -> editorState.edit { replace(0, length, text) } } },
                        enabled = undoRedo.canUndo
                    ) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销") }
                    IconButton(
                        onClick = { vm.redoEditor { text -> editorState.edit { replace(0, length, text) } } },
                        enabled = undoRedo.canRedo
                    ) { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "重做") }
                    IconButton(onClick = { vm.openTts(state.content) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "朗读")
                    }
                    IconButton(onClick = { vm.saveEditorToVault(state.content, state.fileName) }) {
                        Icon(Icons.Default.Lock, contentDescription = "另存到隐私空间")
                    }
                    IconButton(onClick = { vm.openEncodingSave() }) {
                        Icon(Icons.Default.Translate, contentDescription = "编码转换另存")
                    }
                    IconButton(onClick = { vm.openFind() }) {
                        Icon(Icons.Default.Search, contentDescription = "查找")
                    }
                    IconButton(onClick = { vm.decreaseFontSize() }) {
                        Icon(Icons.Default.Remove, contentDescription = "缩小")
                    }
                    IconButton(onClick = { vm.increaseFontSize() }) {
                        Icon(Icons.Default.Add, contentDescription = "放大")
                    }
                    IconButton(
                        onClick = { vm.saveEditor() },
                        enabled = state.isDirty && !state.isLoading
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "保存")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.findVisible) {
                EditorFindBar(vm, state)
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.isLoading -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                    state.error != null -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "错误: ${state.error}",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> {
                        val scroll = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scroll)
                                .padding(12.dp)
                        ) {
                            androidx.compose.foundation.text.BasicTextField(
                                state = editorState,
                                outputTransformation = remember(state.fileName) {
                                    SyntaxHighlightOutput(state.fileName.substringAfterLast('.', "").lowercase())
                                },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = state.fontSize.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(
                                    MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "行 ${state.cursorLine}, 列 ${state.cursorColumn}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { vm.openJumpDialog() },
                    modifier = Modifier.height(24.dp)
                ) {
                    Text("跳转", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${state.totalLines} 行 · ${state.totalChars} 字符",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    EditorDialogs(
        vm = vm,
        showDiscardDialog = showDiscardDialog,
        onDiscardDismiss = { showDiscardDialog = false },
        jumpLineText = jumpLineText,
        onJumpLineTextChange = { jumpLineText = it },
        onJumpApplied = { line ->
            val offset = vm.lineToOffset(line)
            val safeOffset = offset.coerceIn(0, editorState.text.length)
            // 新版 TextFieldState 的 selection 由框架管理，跳转只更新显示的行号
            vm.updateCursorPosition(line, 1)
        }
    )
}