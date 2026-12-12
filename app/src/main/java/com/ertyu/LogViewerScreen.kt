package com.ertyu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp // 👈 修改了导包
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ertyu.engine.AppLogger
import com.ertyu.model.LogStateHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogViewerScreen(vm: MainViewModel) {
    val state by LogStateHolder.state.collectAsState()
    var showDirDialog by remember { mutableStateOf(false) }
    var inputPath by remember { mutableStateOf(AppLogger.getCustomPath() ?: "") }

    BackHandler { vm.closeLogViewer() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("运行日志") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeLogViewer() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { inputPath = AppLogger.getCustomPath() ?: ""; showDirDialog = true }) {
                        Icon(Icons.Default.Settings, "设置目录")
                    }
                    IconButton(onClick = { vm.restartLogCollector() }) {
                        Icon(Icons.Default.Replay, "重启监听")
                    }
                    IconButton(onClick = { vm.refreshLogs() }) {
                        Icon(Icons.Default.Refresh, "刷新")
                    }
                    IconButton(onClick = { vm.exportLogs() }, enabled = !state.isExporting) {
                        // 👇 修改了图标调用
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, "导出")
                    }
                    IconButton(onClick = { vm.clearLogs() }) {
                        Icon(Icons.Default.Delete, "清空")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            
            if (state.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { vm.updateLogSearch(it) },
                placeholder = { Text("搜索应用模块或内容...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { vm.updateLogSearch("") }) { Icon(Icons.Default.Close, null) }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.filterLevel == null, onClick = { vm.setLogFilter(null) }, label = { Text("全部") })
                FilterChip(selected = state.filterLevel == "E", onClick = { vm.setLogFilter("E") }, label = { Text("错误") })
                FilterChip(selected = state.filterLevel == "W", onClick = { vm.setLogFilter("W") }, label = { Text("警告") })
                FilterChip(selected = state.filterLevel == "I", onClick = { vm.setLogFilter("I") }, label = { Text("信息") })
            }
            // 统计条
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("E ${state.stats.errors}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                Text("W ${state.stats.warnings}", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall)
                Text("I ${state.stats.infos}", style = MaterialTheme.typography.labelSmall)
                Text("D ${state.stats.debugs}", style = MaterialTheme.typography.labelSmall)
                Text("${state.stats.totalBytes / 1024}KB", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // 开关行：自动刷新 / 详细日志 / 导出脱敏
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                FilterChip(selected = state.autoRefresh, onClick = { vm.toggleAutoRefresh(!state.autoRefresh) },
                    label = { Text("自动刷新") })
                FilterChip(selected = state.verboseEnabled, onClick = { vm.setVerboseLogging(!state.verboseEnabled) },
                    label = { Text("详细日志") })
                FilterChip(selected = state.exportRedact, onClick = { vm.setExportRedact(!state.exportRedact) },
                    label = { Text("导出脱敏") })
            }
            // 日期选择
            val dates = remember(state.logs) { vm.availableLogDates() }
            if (dates.size > 1) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                    FilterChip(selected = state.selectedDate == null, onClick = { vm.setLogDate(null) },
                        label = { Text("全部日期") })
                    dates.forEach { d ->
                        FilterChip(selected = state.selectedDate == d, onClick = { vm.setLogDate(d) },
                            label = { Text(d) }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.filteredLogs.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("暂无结构化应用日志", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(state.filteredLogs) { log -> 
                        LogRow(log) 
                    }
                }

                if (state.filteredLogcatLines.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(24.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "底层系统日志 (Logcat)", 
                            style = MaterialTheme.typography.titleMedium, 
                            fontWeight = FontWeight.Bold, 
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .background(Color(0xFF1E1E1E), RoundedCornerShape(8.dp))
                                .padding(12.dp)
                        ) {
                            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize()) {
                                items(state.filteredLogcatLines) { line ->
                                    Text(
                                        text = line,
                                        color = Color(0xFFBBBBBB),
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDirDialog) {
        AlertDialog(
            onDismissRequest = { showDirDialog = false },
            title = { Text("自定义日志目录") },
            text = {
                Column {
                    Text("绝对路径（留空恢复默认）", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = inputPath,
                        onValueChange = { inputPath = it },
                        placeholder = { Text("/storage/emulated/0/MyLogs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("当前: ${AppLogger.getLogDir().absolutePath}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateLogDirectory(if (inputPath.isBlank()) null else inputPath.trim())
                    showDirDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showDirDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
fun LogRow(log: com.ertyu.model.LogEntry) {
    val levelColor = when (log.level) {
        "E" -> Color(0xFFF44336)
        "W" -> Color(0xFFFF9800)
        "I" -> Color(0xFF2196F3)
        else -> Color.Gray
    }
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("[${log.level}]", color = levelColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.width(36.dp))
            Text(log.time, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(log.module, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(4.dp))
        Text(log.message, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}