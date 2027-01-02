package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.LargeTextHolder

/**
 * 超大文本只读查看（>24MB 或无法流式编辑的位置）。
 * 按页读取（每次约 256KB），可上一页/下一页翻完整文件，内存只占当前页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeTextPreviewScreen(vm: MainViewModel) {
    val state by LargeTextHolder.state.collectAsState()
    val lines = remember(state.text) { state.text.lines() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.fileName.ifBlank { "大文本只读查看" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeLargeTextPreview() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    state.item?.let { target ->
                        IconButton(onClick = { vm.showOpenWith(target) }) {
                            Icon(Icons.Default.Share, contentDescription = "用其他应用打开")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading && state.text.isEmpty() -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                state.error != null -> Column(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        state.error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    state.item?.let { target ->
                        TextButton(onClick = { vm.showOpenWith(target) }) { Text("用其他应用打开") }
                    }
                }
                else -> {
                    val total = if (state.pageCount > 0) " / 共 ${state.pageCount} 页" else "（总页数未知）"
                    Text(
                        "文件 ${ItemSizeEngine.format(state.totalBytes)} · 第 ${state.pageIndex + 1} 页$total" +
                            " · 只读（每次只加载约 256KB，防止闪退）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    if (state.loading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    SelectionContainer(Modifier.weight(1f)) {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(lines.size, key = { it }) { index ->
                                Text(
                                    lines[index],
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                            item {
                                Text(
                                    "—— 第 ${state.pageIndex + 1} 页结束 ——",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { vm.largeTextPrevPage() },
                            enabled = state.hasPrev && !state.loading
                        ) { Text("上一页") }
                        Text(
                            "第 ${state.pageIndex + 1} 页",
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium
                        )
                        TextButton(
                            onClick = { vm.largeTextNextPage() },
                            enabled = state.hasNext && !state.loading
                        ) { Text("下一页") }
                    }
                }
            }
        }
    }
}
