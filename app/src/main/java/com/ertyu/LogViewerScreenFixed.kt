package com.ertyu

import com.ertyu.OutlinedButton

import com.ertyu.TextButton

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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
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

/**
 * 日志查看器（布局紧凑版）。
 *
 * 修复点：
 * 1. 弃用 Scaffold/TopAppBar（其默认高度与状态栏留白在横屏下会把图标行推到屏幕中间，
 *    图标上方、图标与搜索框之间各出现一大块空白）。改为自定义紧凑图标行，
 *    用 statusBarsPadding() 仅避开状态栏，图标行固定 48dp 紧贴顶部。
 * 2. 日志列表用 weight(1f) 精确占据筛选栏下方全部剩余空间，消除中间空白、
 *    只能滑底部一条的问题。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogViewerScreenFixed(vm: MainViewModel) {
    val state by LogStateHolder.state.collectAsState()
    var showDirDialog by remember { mutableStateOf(false) }
    var inputPath by remember { mutableStateOf(AppLogger.getCustomPath() ?: "") }
    var jumpToNextError by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    BackHandler { vm.closeLogViewer() }

    Column(Modifier.fillMaxSize()) {
        // 紧凑图标行：仅避开状态栏，紧贴顶部，固定高度，无多余空白
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            IconButton(onClick = { vm.closeLogViewer() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
            }
            IconButton(onClick = { inputPath = AppLogger.getCustomPath() ?: ""; showDirDialog = true }) {
                Icon(Icons.Default.Settings, "设置目录")
            }
            IconButton(onClick = { vm.restartLogCollector() }) {
                Icon(Icons.Default.Replay, "重启监听")
            }
            IconButton(onClick = { jumpToNextError = true }) {
                Icon(Icons.Default.ArrowDownward, "下一个错误")
            }
            IconButton(onClick = { vm.refreshLogs() }) {
                Icon(Icons.Default.Refresh, "刷新")
            }
            IconButton(onClick = { vm.exportLogs(errorsOnly = true) }, enabled = !state.isExporting) {
                Icon(Icons.Default.BugReport, "仅导出错误")
            }
            IconButton(onClick = { vm.exportLogs() }, enabled = !state.isExporting) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, "导出")
            }
            IconButton(onClick = { confirmClear = true }) {
                Icon(Icons.Default.Delete, "清空")
            }
        }

        // 内容区：搜索/筛选 + 日志列表，占满图标行下方剩余空间
        Column(Modifier.fillMaxWidth().weight(1f)) {
            if (state.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            // 筛选控件区：按内容高度排布，不抢列表空间
            Column(Modifier.fillMaxWidth()) {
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    singleLine = true
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.filterLevel == null, onClick = { vm.setLogFilter(null) }, label = { Text("全部") })
                    FilterChip(selected = state.filterLevel == "E", onClick = { vm.setLogFilter("E") }, label = { Text("错误") })
                    FilterChip(selected = state.filterLevel == "W", onClick = { vm.setLogFilter("W") }, label = { Text("警告") })
                    FilterChip(selected = state.filterLevel == "I", onClick = { vm.setLogFilter("I") }, label = { Text("信息") })
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { vm.setLogFilter(if (state.filterLevel == "E") null else "E") }) {
                        Text("E ${state.stats.errors}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { vm.setLogFilter(if (state.filterLevel == "W") null else "W") }) {
                        Text("W ${state.stats.warnings}", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { vm.setLogFilter(if (state.filterLevel == "I") null else "I") }) {
                        Text("I ${state.stats.infos}", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { vm.setLogFilter(if (state.filterLevel == "D") null else "D") }) {
                        Text("D ${state.stats.debugs}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text("${state.stats.totalBytes / 1024}KB", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    FilterChip(selected = state.autoRefresh, onClick = { vm.toggleAutoRefresh(!state.autoRefresh) },
                        label = { Text("自动刷新") })
                    FilterChip(selected = state.verboseEnabled, onClick = { vm.setVerboseLogging(!state.verboseEnabled) },
                        label = { Text("详细日志") })
                    FilterChip(selected = state.exportRedact, onClick = { vm.setExportRedact(!state.exportRedact) },
                        label = { Text("导出脱敏") })
                }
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
                val modules = remember(state.logs) { vm.availableLogModules() }
                if (modules.isNotEmpty()) {
                    var moduleExpanded by remember { mutableStateOf(false) }
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                        OutlinedButton(onClick = { moduleExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(state.moduleFilter ?: "全部模块", style = MaterialTheme.typography.labelSmall)
                        }
                        DropdownMenu(expanded = moduleExpanded, onDismissRequest = { moduleExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("全部模块") },
                                onClick = { vm.setModuleFilter(null); moduleExpanded = false }
                            )
                            modules.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m) },
                                    onClick = { vm.setModuleFilter(m); moduleExpanded = false }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 4.dp))
            }

            LaunchedEffect(jumpToNextError) {
                if (jumpToNextError) {
                    jumpToNextError = false
                    val idx = state.filteredLogs.indexOfFirst { it.level == "E" || it.level == "F" }
                    if (idx >= 0) listState.animateScrollToItem(idx)
                    else vm.showToast("当前没有错误日志")
                }
            }

            // 日志列表：weight(1f) 占据筛选栏下方的全部剩余空间
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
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
                        LogRowFixed(log, state.searchQuery)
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

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空所有日志") },
            text = { Text("将删除全部日志文件（含轮转副本），不可恢复。确定吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearLogs()
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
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
private fun LogRowFixed(log: com.ertyu.model.LogEntry, query: String = "") {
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
        Text(
            text = buildHighlightedFixed(log.message, query),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace
        )
    }
}

private fun buildHighlightedFixed(text: String, query: String): androidx.compose.ui.text.AnnotatedString {
    if (query.isBlank()) return androidx.compose.ui.text.AnnotatedString(text)
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        var from = 0
        while (true) {
            val idx = text.indexOf(query, from, ignoreCase = true)
            if (idx < 0) break
            addStyle(
                androidx.compose.ui.text.SpanStyle(background = Color(0xFFFFEB3B)),
                idx, idx + query.length
            )
            from = idx + query.length
        }
    }
}
