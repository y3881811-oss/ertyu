package com.ertyu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ThemePackData
import com.ertyu.engine.ThemePackStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

object ThemeGalleryHolder {
    val visible = MutableStateFlow(false)
}

/** 主题画廊：列出已导入的主题包，预览 + 一键切换/删除 */
@Composable
fun ThemeGalleryScreen(vm: MainViewModel) {
    val visible by ThemeGalleryHolder.visible.collectAsState()
    if (!visible) return
    val context = LocalContext.current
    val active by ThemePackStore.data.collectAsState()
    var packs by remember { mutableStateOf(ThemePackStore.listPacks(context)) }
    fun refresh() {
        packs = ThemePackStore.listPacks(context)
    }

    BackHandler { ThemeGalleryHolder.visible.value = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("主题画廊") },
                navigationIcon = {
                    IconButton(onClick = { ThemeGalleryHolder.visible.value = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                "点卡片一键切换。在 设置 → 外观 → 主题包 里可导入 .eyu-theme 压缩包。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (active != null) {
                TextButton(onClick = {
                    removeThemePack(context)
                    refresh()
                    vm.showToast("已取消主题包")
                }) { Text("不使用主题包（还原普通外观）") }
            }
            if (packs.isEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    "还没有主题包。\n导入一个 .eyu-theme 后会出现在这里。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
                ) {
                    items(packs, key = { it.dir }) { p ->
                        ThemePackCard(
                            p = p,
                            activeDir = active?.dir,
                            onApply = {
                                if (vm.activateThemePack(context, p.dir)) {
                                    refresh()
                                    vm.showToast("已切换到「${p.name}」")
                                } else {
                                    vm.showToast("主题应用失败")
                                }
                            },
                            onDelete = {
                                if (active?.dir == p.dir) {
                                    removeThemePack(context)
                                } else {
                                    ThemePackStore.deletePackDir(context, p.dir)
                                }
                                refresh()
                                vm.showToast("已删除主题包")
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePackCard(
    p: ThemePackData,
    activeDir: String?,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val active = p.dir == activeDir
    val imgPath = p.previewFile ?: p.backgroundFile
    val bmp by produceState<android.graphics.Bitmap?>(initialValue = null, imgPath) {
        value = if (imgPath == null) {
            null
        } else {
            withContext(Dispatchers.IO) { ThemePackStore.loadPreviewBitmap(imgPath, 480) }
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onApply() },
        colors = if (active) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val b = bmp
            if (b != null) {
                Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleSmall)
                Row(Modifier.padding(vertical = 3.dp)) {
                    val pal = p.light ?: p.dark
                    if (pal != null) {
                        listOf(pal.primary, pal.secondary, pal.tertiary, pal.background).forEach { c ->
                            if (c != 0L) {
                                Box(
                                    Modifier
                                        .padding(end = 4.dp)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                )
                            }
                        }
                    }
                }
                Text(
                    buildList {
                        add(if (p.light != null || p.dark != null) "双套调色板" else "无调色板")
                        if (p.hasGradient) add("渐变")
                        if (p.font != null) add("字体")
                        if (p.background != null) add("背景")
                        if (p.effects != null) add("动效")
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (active) {
                    Text(
                        "使用中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = onDelete) { Text("删除") }
            }
        }
    }
}
