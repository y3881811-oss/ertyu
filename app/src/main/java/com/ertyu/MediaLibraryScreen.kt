package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.MediaLibrary
import com.ertyu.model.MediaLibraryHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaLibraryScreen(vm: MainViewModel) {
    val state by MediaLibraryHolder.state.collectAsState()
    val groups = remember(state.items) { MediaLibrary.groupByDay(state.items) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("媒体库") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeMediaLibrary() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = state.kind.ordinal) {
                MediaLibrary.Kind.values().forEach { kind ->
                    Tab(
                        selected = state.kind == kind,
                        onClick = { vm.selectMediaLibraryKind(kind) },
                        text = { Text(kind.label) }
                    )
                }
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "系统媒体库里还没有${state.kind.label}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    groups.forEach { (day, list) ->
                        item(key = "h_$day") {
                            Text(
                                "$day · ${list.size} 项",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        items(list, key = { it.id.toString() + "_" + it.path }) { item ->
                            val sub = buildString {
                                append(timeFmt.format(Date(item.dateModified)))
                                if (item.size > 0) append(" · ${ItemSizeEngine.format(item.size)}")
                                if (item.durationMs > 0) append(" · ${fmtDuration(item.durationMs)}")
                                if (item.artist.isNotBlank()) append(" · ${item.artist}")
                                if (item.album.isNotBlank()) append(" · ${item.album}")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { vm.openMediaItemWithSystem(item) }
                                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { vm.locateMediaItem(item) }) { Text("定位") }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

private fun fmtDuration(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
