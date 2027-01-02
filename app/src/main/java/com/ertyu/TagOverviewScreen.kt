package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.TagOverviewHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagOverviewScreen(vm: MainViewModel) {
    val state by TagOverviewHolder.state.collectAsState()
    BackHandler { vm.closeTagOverview() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("标签与备注") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeTagOverview() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 回收站摘要
            state.trash?.let { t ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("回收站", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text("${t.count} 项 · ${ItemSizeEngine.format(t.totalBytes)}")
                            Text(
                                "实际占用 ${ItemSizeEngine.format(t.dirBytes)} · 最老 ${t.oldestDays} 天" +
                                    if (t.expiringSoon > 0) " · ${t.expiringSoon} 项即将清理" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (t.expiringSoon > 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { vm.closeTagOverview(); vm.openRecycleBin() }) {
                                Text("打开回收站")
                            }
                        }
                    }
                }
            }

            // 颜色标签
            item { Text("颜色标签（${state.colors.size}）", style = MaterialTheme.typography.titleMedium) }
            items(state.colors, key = { it.path }) { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.openTaggedFile(c.path) }
                        .background(c.color.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(16.dp).background(c.color, RoundedCornerShape(4.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(c.colorName, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { vm.removeColorFromOverview(c.path) }) {
                        Icon(Icons.Default.Close, "移除")
                    }
                }
            }

            // 备注
            item {
                OutlinedTextField(
                    value = state.noteSearch,
                    onValueChange = { vm.updateTagOverviewNoteSearch(it) },
                    label = { Text("搜索备注内容") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("备注（${state.notes.size}）", style = MaterialTheme.typography.titleMedium)
            }
            items(
                state.notes.filter {
                    state.noteSearch.isBlank() || it.text.contains(state.noteSearch, true) ||
                        it.name.contains(state.noteSearch, true)
                },
                key = { it.path }
            ) { n ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.openTaggedFile(n.path) }
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(n.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(n.text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { vm.deleteNoteFromOverview(n.path) }) {
                        Icon(Icons.Default.Delete, "删除备注")
                    }
                }
            }
        }
    }
}
