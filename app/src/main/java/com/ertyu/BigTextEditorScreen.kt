package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.BigTextEditHolder

/**
 * 超大文本分页编辑（>24MB）。
 * 每页约 32KB：可以直接编辑当前页，上一页/下一页/跳页；改动留在内存，
 * 保存时未改页原样拷贝、改过的页写回（内存只占当前页 + 改过的页）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BigTextEditorScreen(vm: MainViewModel) {
    val state by BigTextEditHolder.state.collectAsState()
    val tf = rememberTextFieldState(state.pageText)
    var lastLoaded by remember { mutableStateOf(state.pageText) }
    var pageModified by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var jumpVisible by remember { mutableStateOf(false) }
    var jumpText by remember { mutableStateOf("") }

    LaunchedEffect(state.pageIndex, state.version) {
        val t = state.pageText
        if (tf.text.toString() != t) {
            tf.edit { replace(0, length, t) }
        }
        lastLoaded = t
        pageModified = false
    }
    LaunchedEffect(Unit) {
        snapshotFlow { tf.text.toString() }.collect { text ->
            if (text != lastLoaded) {
                lastLoaded = text
                pageModified = true
            }
        }
    }

    val commit: () -> Unit = {
        vm.commitBigTextPage(tf.text.toString())
        pageModified = false
    }
    val closeOrAsk: () -> Unit = {
        if (state.dirty || pageModified) showDiscard = true else vm.closeBigTextEditor()
    }
    val goPage: (Int) -> Unit = { target ->
        if (target in 0 until state.pageCount && target != state.pageIndex) {
            commit()
            vm.bigTextLoadPage(target)
        }
    }

    BackHandler { closeOrAsk() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.fileName.ifBlank { "大文本编辑" } +
                            if (state.dirty || pageModified) " *" else "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { closeOrAsk() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            commit()
                            vm.bigTextSave()
                        },
                        enabled = (state.dirty || pageModified) && !state.saving && !state.loading
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "保存")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading && state.pageText.isEmpty() -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                state.error != null && state.pageText.isEmpty() -> Column(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { vm.closeBigTextEditor() }) { Text("返回") }
                }
                else -> {
                    Text(
                        "文件 ${ItemSizeEngine.format(state.totalBytes)} · 第 ${state.pageIndex + 1} / ${state.pageCount} 页" +
                            " · 每页约 32KB · 已改 ${state.editedCount} 页" +
                            (if (state.charsetName.isNotBlank()) " · ${state.charsetName}" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    if (state.loading || state.saving) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        val scroll = rememberScrollState()
                        BasicTextField(
                            state = tf,
                            enabled = !state.loading && !state.saving,
                            textStyle = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scroll)
                                .padding(12.dp)
                        )
                    }
                    HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { goPage(state.pageIndex - 1) },
                            enabled = state.pageIndex > 0 && !state.loading && !state.saving
                        ) { Text("上一页") }
                        Text(
                            "第 ${state.pageIndex + 1} / ${state.pageCount} 页",
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !state.loading && !state.saving) {
                                    jumpText = ""
                                    jumpVisible = true
                                },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = { goPage(state.pageIndex + 1) },
                            enabled = state.pageIndex + 1 < state.pageCount && !state.loading && !state.saving
                        ) { Text("下一页") }
                    }
                }
            }
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text("有未保存的修改") },
            text = { Text("要保存后再退出吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    commit()
                    vm.bigTextSave(closeAfter = true)
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscard = false
                    vm.closeBigTextEditor()
                }) { Text("不保存") }
            }
        )
    }

    if (jumpVisible) {
        AlertDialog(
            onDismissRequest = { jumpVisible = false },
            title = { Text("跳转到页") },
            text = {
                OutlinedTextField(
                    value = jumpText,
                    onValueChange = { s -> jumpText = s.filter { it.isDigit() }.take(7) },
                    singleLine = true,
                    label = { Text("页码 1 - ${state.pageCount}") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = jumpText.toIntOrNull()
                    if (n == null || n < 1 || n > state.pageCount) {
                        vm.showToast("请输入 1 - ${state.pageCount} 的页码")
                    } else {
                        jumpVisible = false
                        goPage(n - 1)
                    }
                }) { Text("跳转") }
            },
            dismissButton = {
                TextButton(onClick = { jumpVisible = false }) { Text("取消") }
            }
        )
    }
}
