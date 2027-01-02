package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.BackupConfig
import com.ertyu.engine.BackupStore
import com.ertyu.model.BackupHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(vm: MainViewModel) {
    val state by BackupHolder.state.collectAsState()
    val configs by BackupStore.configs.collectAsState()
    var showEdit by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<BackupConfig?>(null) }

    BackHandler { vm.closeBackup() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("备份与同步") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeBackup() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { editTarget = null; showEdit = true }) {
                        Icon(Icons.Default.Add, contentDescription = "新建备份")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val context = LocalContext.current
            var bgSync by remember { mutableStateOf(com.ertyu.engine.BackupScheduler.isEnabled(context)) }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("后台定时同步", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "每 6 小时在后台检查到期备份（系统可能延迟执行）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = bgSync,
                    onCheckedChange = { enabled ->
                        bgSync = enabled
                        com.ertyu.engine.BackupScheduler.setEnabled(context, enabled)
                        vm.showToast(if (enabled) "已开启后台定时同步" else "已关闭后台定时同步")
                    }
                )
            }
            HorizontalDivider()
            if (state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progressText, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), maxLines = 1)
            }
            if (configs.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有备份任务\n右上角 + 新建：选源目录和目标目录，按天自动增量备份",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(configs, key = { it.id }) { cfg ->
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(cfg.name, style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(cfg.srcPath, style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text("→ " + cfg.dstPath, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "每 ${cfg.intervalDays} 天 · " +
                                            if (cfg.lastRunMs > 0) "上次 " + SimpleDateFormat("MM-dd HH:mm",
                                                Locale.getDefault()).format(Date(cfg.lastRunMs))
                                            else "还没跑过" +
                                                if (cfg.deleteExtras) " · 会删除目标多余文件" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { vm.runBackupNow(cfg) }, enabled = !state.busy) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "立即备份")
                                }
                                IconButton(onClick = { vm.removeBackupConfig(cfg.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除",
                                        tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showEdit) {
        BackupEditDialog(
            vm = vm,
            initial = editTarget,
            onDismiss = { showEdit = false }
        )
    }
}

@Composable
private fun BackupEditDialog(vm: MainViewModel, initial: BackupConfig?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var src by remember { mutableStateOf(initial?.srcPath ?: "") }
    var dst by remember { mutableStateOf(initial?.dstPath ?: "") }
    var days by remember { mutableStateOf((initial?.intervalDays ?: 1).toString()) }
    var deleteExtras by remember { mutableStateOf(initial?.deleteExtras ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建备份任务") },
        text = {
            Column(Modifier.heightIn(max = 420.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("名称（可空）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = src, onValueChange = { src = it },
                    label = { Text("源目录") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = {
                    vm.leftPanel.value.currentUri?.path?.let { src = it }
                }) { Text("用左面板当前目录") }
                OutlinedTextField(value = dst, onValueChange = { dst = it },
                    label = { Text("目标目录") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = {
                    vm.rightPanel.value.currentUri?.path?.let { dst = it }
                }) { Text("用右面板当前目录") }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = days, onValueChange = { days = it.filter { c -> c.isDigit() } },
                    label = { Text("间隔天数（0 = 不自动跑）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = deleteExtras, onCheckedChange = { deleteExtras = it })
                    Text("删除目标里源目录没有的文件（镜像）", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.saveBackupConfig(name, src.trim(), dst.trim(), days.toIntOrNull() ?: 1, deleteExtras)
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
