package com.ertyu

import com.ertyu.TopAppBar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ertyu.engine.MemoryOverlayPrefs
import com.ertyu.model.MemoryMonitorHolder

private data class MemSlice(val label: String, val kb: Long, val color: Color)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryMonitorScreen(vm: MainViewModel) {
    val state by MemoryMonitorHolder.state.collectAsState()
    val context = LocalContext.current
    val showOverlay by MemoryOverlayPrefs.show.collectAsState()
    val s = state.snapshot
    val total = s.totalKb

    val slices = listOf(
        MemSlice("Java 堆", s.javaHeapKb, Color(0xFF2196F3)),
        MemSlice("Native 堆", s.nativeHeapKb, Color(0xFFFF7043)),
        MemSlice("代码", s.codeKb, Color(0xFF4CAF50)),
        MemSlice("栈", s.stackKb, Color(0xFFFFC107)),
        MemSlice("图形", s.graphicsKb, Color(0xFFE91E63)),
        MemSlice("其他私有内存", s.privateOtherKb, Color(0xFF673AB7)),
        MemSlice("系统与共享", s.systemKb, Color(0xFF2E7D32))
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("实时内存占用") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeMemoryMonitor() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.showToast("主进程 PSS/RSS，每 2 秒自动刷新") }) {
                        Icon(Icons.Default.Info, contentDescription = "说明")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Text("主进程 · 每 2 秒刷新", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp))
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

            // 总 PSS / 总 RSS / 交换内存
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Metric("总 PSS", s.totalPssKb, Modifier.weight(1f))
                Metric("总 RSS", s.totalRssKb, Modifier.weight(1f))
                Metric("交换内存", s.swapKb, Modifier.weight(1f))
            }

            Spacer(Modifier.height(16.dp))
            // 应用内内存浮窗开关
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("应用内内存浮窗", style = MaterialTheme.typography.bodyLarge)
                    Text("在其他页面显示内存占用，点击可展开",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = showOverlay, onCheckedChange = { MemoryOverlayPrefs.set(context, it) })
            }

            Spacer(Modifier.height(16.dp))
            Text("PSS 构成", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp))
            Spacer(Modifier.height(8.dp))

            if (!s.partsReliable) {
                Text(
                    "当前设备不支持 PSS 分项统计（memtrack 不可用），仅显示总 PSS / RSS 数值。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                )
                Spacer(Modifier.height(24.dp))
            } else {

            // 饼图
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(200.dp)) {
                    val stroke = 90f
                    val diameter = size.minDimension - stroke
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                    var start = -90f
                    slices.forEach { sl ->
                        if (sl.kb <= 0) return@forEach
                        val sweep = (sl.kb.toFloat() / total) * 360f
                        drawArc(
                            color = sl.color, startAngle = start, sweepAngle = sweep,
                            useCenter = false, topLeft = topLeft,
                            size = Size(diameter, diameter), style = Stroke(stroke)
                        )
                        start += sweep
                    }
                }
            }

            // 分类列表
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("分类", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text("占用量", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text("占比", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.6f))
                }
                HorizontalDivider()
                slices.forEach { sl ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.size(10.dp)) { drawCircle(sl.color) }
                            Spacer(Modifier.width(8.dp))
                            Text(sl.label, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(kbText(sl.kb), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(String.format("%.1f%%", sl.kb * 100f / total),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.6f))
                    }
                }
            }
            } // end else
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Metric(label: String, kb: Long, modifier: Modifier) {
    val (value, unit) = splitKb(kb)
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Text(unit, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 输入单位是 KB（getMemoryStat / ActivityManager / VmRSS 均为 KB） */
private fun splitKb(kb: Long): Pair<String, String> = when {
    kb >= 1024 -> String.format("%.1f", kb / 1024f) to "MB"
    else -> "$kb" to "KB"
}

private fun kbText(kb: Long): String {
    val (v, u) = splitKb(kb)
    return "$v $u"
}
