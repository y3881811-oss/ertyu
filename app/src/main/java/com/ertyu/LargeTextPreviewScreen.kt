package com.ertyu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.LargeTextHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeTextPreviewScreen(vm: MainViewModel) {
    val state by LargeTextHolder.state.collectAsState()
    val lines = remember(state.text) { state.text.lines() }
    val clipboard = LocalClipboardManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.fileName.ifBlank { "大文本预览" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeLargeTextPreview() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                    Text(
                        "文件 ${ItemSizeEngine.format(state.totalBytes)}，只读预览前 ${ItemSizeEngine.format(state.text.length.toLong())}" +
                            "（大文件不完整加载，避免闪退）。完整内容可用「用其他应用打开」查看。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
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
                                    "—— 预览结束 ——",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(state.text))
                            vm.showToast("已复制预览文本")
                        }) { Text("复制预览文本") }
                        state.item?.let { target ->
                            TextButton(onClick = { vm.showOpenWith(target) }) { Text("用其他应用打开") }
                        }
                    }
                }
            }
        }
    }
}
