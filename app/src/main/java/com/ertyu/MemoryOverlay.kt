package com.ertyu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ertyu.engine.MemoryMonitorEngine
import com.ertyu.engine.MemoryOverlayPrefs
import com.ertyu.engine.MemorySnapshot
import com.ertyu.model.MemoryMonitorHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * 应用内内存浮窗：开关打开且不在内存页时，在主界面右下角显示一个小条，
 * 点击展开显示 PSS 构成。不申请 SYSTEM_ALERT_WINDOW 权限，只在 App 内显示。
 */
@Composable
fun MemoryOverlay(vm: MainViewModel) {
    val context = LocalContext.current
    val show by MemoryOverlayPrefs.show.collectAsState()
    val pageVisible by MemoryMonitorHolder.state.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    var snap by remember { mutableStateOf(MemorySnapshot()) }
    val scope = rememberCoroutineScope()

    // 浮窗开启时独立采样（内存页自己的采样在页面关闭后会停止，这里独立）
    LaunchedEffect(show) {
        while (isActive && show) {
            snap = MemoryMonitorEngine.sample(context)
            delay(2000L)
        }
    }

    if (!show || pageVisible.visible) return

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        Column(
            modifier = Modifier
                .padding(end = 12.dp, bottom = 100.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xCC202020))
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                "内存 ${fmt(snap.totalPssKb)}",
                color = Color.White, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(top = 6.dp)) {
                    Text("PSS ${fmt(snap.totalPssKb)} · RSS ${fmt(snap.totalRssKb)}",
                        color = Color(0xFFB0B0B0), style = MaterialTheme.typography.labelSmall)
                    Text("Java ${fmt(snap.javaHeapKb)} · Native ${fmt(snap.nativeHeapKb)}",
                        color = Color(0xFFB0B0B0), style = MaterialTheme.typography.labelSmall)
                    Text("代码 ${fmt(snap.codeKb)} · 图形 ${fmt(snap.graphicsKb)}",
                        color = Color(0xFFB0B0B0), style = MaterialTheme.typography.labelSmall)
                    Text("点击${if (expanded) "收起" else "展开"}",
                        color = Color(0xFF808080), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun fmt(kb: Long): String = when {
    kb >= 1024 * 1024 -> String.format("%.1fMB", kb / 1024f / 1024f)
    kb >= 1024 -> String.format("%.0fKB", kb / 1024f)
    else -> "${kb}B"
}
