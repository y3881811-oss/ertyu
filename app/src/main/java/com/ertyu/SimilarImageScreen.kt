package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.Button

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.ThumbnailLoader
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimilarImageScreen(vm: MainViewModel, rootDir: File) {
    val state by vm.similarImageState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("相似图片清理（已选 ${state.selectedFiles.size}）") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeSimilarImageScan() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.selectSimilarImageStrategy("largest") }) {
                        Icon(Icons.Default.Save, contentDescription = "每组保留最大")
                    }
                    IconButton(onClick = { vm.selectSimilarImageStrategy("newest") }) {
                        Icon(Icons.Default.Update, contentDescription = "每组保留最新")
                    }
                    IconButton(onClick = { vm.deleteSelectedSimilarImages() }) {
                        Icon(Icons.Default.Delete, contentDescription = "删除选中")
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            state.progressText.ifBlank { "还没有扫描" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { vm.startSimilarImageScan(rootDir) }) {
                            Text("开始扫描相似图片")
                        }
                    }
                }
            } else {
                Text(
                    "共 ${state.groups.size} 组相似图片（感知哈希相近，非完全相同）。点右上角可按「保留最大/最新」自动勾选",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                LazyColumn(Modifier.fillMaxSize()) {
                    state.groups.forEachIndexed { index, group ->
                        item(key = "h_$index") {
                            Text(
                                "组 ${index + 1}（${group.files.size} 张）",
                                Modifier.padding(16.dp, 8.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(group.files, key = { it.absolutePath }) { file ->
                            val isSelected = state.selectedFiles.contains(file.absolutePath)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.toggleSimilarImageSelection(file.absolutePath) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { vm.toggleSimilarImageSelection(file.absolutePath) }
                                )
                                SimilarThumb(file)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        file.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${ItemSizeEngine.format(file.length())} · ${file.parent}",
                                        style = MaterialTheme.typography.labelSmall,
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

@Composable
private fun SimilarThumb(file: File) {
    val bmp by produceState<Bitmap?>(initialValue = null, file.absolutePath) {
        value = try {
            ThumbnailLoader.load(file.absolutePath, false)
        } catch (_: Exception) {
            null
        }
    }
    val b = bmp
    if (b != null) {
        Image(
            bitmap = b.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(4.dp))
        )
    } else {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("图", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
