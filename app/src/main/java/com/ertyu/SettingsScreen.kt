package com.ertyu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ertyu.model.PanelMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings by vm.settingsState.collectAsState()
    val decimalUnits by com.ertyu.engine.SizeUnitPrefs.decimal.collectAsState()
    val hideSystem by com.ertyu.engine.SystemFileFilter.hide.collectAsState()
    val showThumbnails by com.ertyu.engine.ThumbnailPrefs.show.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("设置")) },
                navigationIcon = {
                    IconButton(onClick = { vm.closeSettings() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            SectionTitle("面板模式")
            PanelMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { vm.setPanelMode(mode) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = settings.panelMode == mode, onClick = { vm.setPanelMode(mode) })
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(text = when (mode) { PanelMode.AUTO -> "自动"; PanelMode.DUAL -> "双面板"; PanelMode.SINGLE -> "单面板" }, style = MaterialTheme.typography.bodyLarge)
                        Text(text = mode.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            SettingsAppearance(vm)

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            SettingsAdvanced(vm)

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            Spacer(Modifier.height(16.dp)); SectionTitle("浏览")
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("默认显示隐藏文件"), style = MaterialTheme.typography.bodyLarge)
                    Text("开启后每次打开目录都会显示以 . 开头的文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.showHiddenByDefault, onCheckedChange = { vm.setShowHiddenDefault(it) })
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("隐藏系统文件"), style = MaterialTheme.typography.bodyLarge)
                    Text("列表里不显示 Android / DCIM / Download 等常见系统目录，不影响真实文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = hideSystem, onCheckedChange = {
                    com.ertyu.engine.SystemFileFilter.set(context, it)
                    vm.applyListFilterChanges()
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("显示图片/视频缩略图"), style = MaterialTheme.typography.bodyLarge)
                    Text("关闭后列表只显示文件图标，滚动更流畅、更省电", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = showThumbnails, onCheckedChange = {
                    com.ertyu.engine.ThumbnailPrefs.set(context, it)
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("使用回收站"), style = MaterialTheme.typography.bodyLarge)
                    Text("删除文件时默认移入回收站，防止误删", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.useRecycleBin, onCheckedChange = { vm.setUseRecycleBin(it) })
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("文件大小用十进制单位", style = MaterialTheme.typography.bodyLarge)
                    Text("关闭：1024 进制 KB/MB；开启：1000 进制 kB/MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = decimalUnits, onCheckedChange = {
                    com.ertyu.engine.SizeUnitPrefs.set(context, it)
                })
            }

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            SettingsWebDav(vm)

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            Spacer(Modifier.height(16.dp)); SectionTitle("备份与恢复")
            SettingsBackupSection(vm)

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            Spacer(Modifier.height(16.dp)); SectionTitle("日志")
            Row(modifier = Modifier.fillMaxWidth().clickable { vm.openLogViewer() }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BugReport, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("查看/抓取日志", style = MaterialTheme.typography.bodyLarge)
                    Text("浏览已保存的日志，或抓取当前运行日志", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(16.dp)); HorizontalDivider()

            Spacer(Modifier.height(16.dp)); SectionTitle("帮助")
            Row(modifier = Modifier.fillMaxWidth().clickable { vm.openHelp() }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("操作说明", style = MaterialTheme.typography.bodyLarge)
                    Text("查看当前模式下的完整操作指南", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text = tr(text), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp))
}
