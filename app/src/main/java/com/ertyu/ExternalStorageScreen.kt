package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ertyu.engine.ExternalStorageScanner
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.ExternalStorageHolder
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExternalStorageScreen(vm: MainViewModel) {
    val context = LocalContext.current
    var volumes by remember { mutableStateOf(ExternalStorageScanner.list(context)) }

    // U 盘 / SD 卡插拔后自动刷新
    DisposableEffect(Unit) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addDataScheme("file")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                volumes = ExternalStorageScanner.list(context)
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("外接存储（USB OTG / SD 卡）") },
                navigationIcon = {
                    IconButton(onClick = { ExternalStorageHolder.visible.value = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { volumes = ExternalStorageScanner.list(context) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "已挂载的外接存储卷。插入 U 盘或 SD 卡后通常会自动出现；拿不到路径时可用「SAF 授权目录」授权该 U 盘。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            if (volumes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("未检测到外接存储\n插入 USB OTG U 盘或 SD 卡后会自动刷新",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(volumes, key = { it.path }) { vol ->
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SdCard, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(vol.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        vol.path,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    if (vol.totalBytes > 0) {
                                        Text(
                                            "可用 ${ItemSizeEngine.format(vol.freeBytes)} / 共 ${ItemSizeEngine.format(vol.totalBytes)}" +
                                                if (vol.removable) " · 可移除" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    ExternalStorageHolder.visible.value = false
                                    vm.openDirectory(true, Uri.fromFile(File(vol.path)))
                                }) { Text("打开到左侧") }
                                TextButton(onClick = {
                                    ExternalStorageHolder.visible.value = false
                                    vm.openDirectory(false, Uri.fromFile(File(vol.path)))
                                }) { Text("打开到右侧") }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
