package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import com.ertyu.Button

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentSearchScreen(vm: MainViewModel, rootDir: java.io.File) {
    val state by vm.contentSearchState.collectAsState()
    var keyword by remember { mutableStateOf("") }
    var showReplace by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        placeholder = { Text("搜索文件内容...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeContentSearch() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { showReplace = true }, enabled = state.results.isNotEmpty()) {
                        Text("替换")
                    }
                    TextButton(onClick = { vm.startContentSearch(rootDir, keyword) }) {
                        Text("搜索")
                    }
                }
            )
        }
    ) { padding ->
        if (showReplace) {
            var from by remember { mutableStateOf(keyword) }
            var to by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showReplace = false },
                title = { Text("批量替换搜索结果") },
                text = {
                    Column {
                        Text("将替换 ${state.results.size} 条结果所在文件里的内容")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = from, onValueChange = { from = it },
                            label = { Text("查找") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = to, onValueChange = { to = it },
                            label = { Text("替换为") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("⚠️ 会直接改写文件，先写临时副本再替换；中文编码按原编码写回。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showReplace = false
                        vm.replaceInSearchResults(from, to) {}
                    }, enabled = from.isNotBlank()) { Text("全部替换") }
                },
                dismissButton = {
                    TextButton(onClick = { showReplace = false }) { Text("取消") }
                }
            )
        }
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.isSearching) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            LazyColumn {
                items(state.results) { res ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                // 1. 将 File 包装成 FileItem
                                val fileUri = android.net.Uri.fromFile(res.file)
                                val item = com.ertyu.model.FileItem(
                                    name = res.file.name,
                                    uriString = fileUri.toString(),
                                    uri = fileUri,
                                    isDirectory = false,
                                    path = res.file.absolutePath
                                )
                                
                                // 2. 调用你项目里现成的 openFile 方法
                                vm.openFile(item)
                                
                                // 3. 关闭搜索界面
                                vm.closeContentSearch()
                            }
                            .padding(16.dp)
                    ) {
                        Text(
                            text = res.file.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "第 ${res.lineNum} 行: ${res.content}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateScanScreen(vm: MainViewModel, rootDir: java.io.File) {
    val state by vm.duplicateScanState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("重复文件清理 (已选 ${state.selectedFiles.size})") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeDuplicateScan() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.selectDuplicateStrategy("newest") }) {
                        Icon(Icons.Default.Update, "保留最新")
                    }
                    IconButton(onClick = { vm.selectDuplicateStrategy("largest") }) {
                        Icon(Icons.Default.Save, "保留最大")
                    }
                    IconButton(onClick = { vm.deleteSelectedDuplicates() }) {
                        Icon(Icons.Default.Delete, "删除选中")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.isScanning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progressText, Modifier.padding(16.dp))
            } else if (state.groups.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Button(onClick = { vm.startDuplicateScan(rootDir) }) {
                        Text("开始扫描重复文件")
                    }
                }
            } else {
                LazyColumn {
                    state.groups.forEachIndexed { index, group ->
                        item {
                            Text(
                                "组 ${index + 1} (${group.files.size} 个文件)",
                                Modifier.padding(16.dp, 8.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(group.files) { file ->
                            val isSelected = state.selectedFiles.contains(file.absolutePath)
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.toggleDuplicateSelection(file.absolutePath) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { vm.toggleDuplicateSelection(file.absolutePath) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(file.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        file.absolutePath,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}