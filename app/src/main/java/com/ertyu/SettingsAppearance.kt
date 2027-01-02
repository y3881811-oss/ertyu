package com.ertyu

import com.ertyu.TextButton

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ertyu.ui.AccentPalette

@Composable
fun SettingsAppearance(vm: MainViewModel) {
    val settings by vm.settingsState.collectAsState()
    val context = LocalContext.current
    val english by com.ertyu.engine.LanguagePrefs.english.collectAsState()

    Text(tr("主题"), style = MaterialTheme.typography.titleSmall)
    listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (mode, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setThemeMode(mode) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.themeMode == mode, onClick = { vm.setThemeMode(mode) })
            Spacer(Modifier.width(8.dp))
            Text(tr(label), style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(12.dp))
    Text(tr("列表密度"), style = MaterialTheme.typography.titleSmall)
    listOf(0 to "紧凑", 1 to "标准", 2 to "宽松").forEach { (value, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setListDensity(value) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.listDensity == value, onClick = { vm.setListDensity(value) })
            Spacer(Modifier.width(8.dp))
            Text(tr(label), style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(12.dp))
    Text(tr("强调色"), style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AccentPalette.names.indices.forEach { index ->
            val color = AccentPalette.colorOf(index)
            val selected = settings.accentColor == index
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Spacer(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { vm.setAccentColor(index) }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = AccentPalette.names[index],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    Text("自定义主题色", style = MaterialTheme.typography.titleSmall)
    val customPrimary = settings.customPrimary
    var colorDialog by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (customPrimary != 0L) Color(customPrimary) else MaterialTheme.colorScheme.primary)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (customPrimary == 0L) "未启用（用上面的强调色）" else "已启用：按钮/开关等主色",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "任意调色，浅色/深色模式自动适配文字对比",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { colorDialog = true }) { Text("调色") }
        if (customPrimary != 0L) {
            TextButton(onClick = { vm.setCustomPrimary(0L) }) { Text("关闭") }
        }
    }
    if (colorDialog) {
        var hue by remember { mutableFloatStateOf(210f) }
        var sat by remember { mutableFloatStateOf(0.7f) }
        var value by remember { mutableFloatStateOf(0.9f) }
        val preview = com.ertyu.ui.ThemeColors.hsv(hue, sat, value)
        AlertDialog(
            onDismissRequest = { colorDialog = false },
            title = { Text("自定义主题色") },
            text = {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(preview)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("色相 ${hue.toInt()}°", style = MaterialTheme.typography.labelSmall)
                    Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                    Text("饱和度 ${(sat * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                    Text("亮度 ${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setCustomPrimary(preview.toArgb().toLong() and 0xFFFFFFFFL)
                    colorDialog = false
                    vm.showToast("已应用自定义主题色")
                }) { Text("应用") }
            },
            dismissButton = {
                TextButton(onClick = { colorDialog = false }) { Text("取消") }
            }
        )
    }

    Spacer(Modifier.height(12.dp))
    Text("按钮风格", style = MaterialTheme.typography.titleSmall)
    listOf(0 to "填充（默认）", 1 to "浅色", 2 to "描边", 3 to "文字").forEach { (v, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setButtonStyle(v) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.buttonStyle == v, onClick = { vm.setButtonStyle(v) })
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
    Spacer(Modifier.height(6.dp))
    Text("按钮形状", style = MaterialTheme.typography.titleSmall)
    listOf(0 to "胶囊（默认）", 1 to "圆角", 2 to "小圆角", 3 to "直角").forEach { (v, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setButtonShape(v) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.buttonShape == v, onClick = { vm.setButtonShape(v) })
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(tr("Material You 动态取色（Android 12+）"), style = MaterialTheme.typography.bodyLarge)
            Text(
                tr("跟随壁纸取色，开启后忽略上面的强调色"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = settings.dynamicColor && android.os.Build.VERSION.SDK_INT >= 31,
            enabled = android.os.Build.VERSION.SDK_INT >= 31,
            onCheckedChange = { vm.setDynamicColor(it) }
        )
    }

    Spacer(Modifier.height(12.dp))
    Text(tr("语言 / Language"), style = MaterialTheme.typography.titleSmall)
    listOf(false to "简体中文", true to "English").forEach { (en, label) ->
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable { com.ertyu.engine.LanguagePrefs.set(context, en) }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = english == en,
                onClick = { com.ertyu.engine.LanguagePrefs.set(context, en) }
            )
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(12.dp))
    Text("背景图片", style = MaterialTheme.typography.titleSmall)
    val bgPath by com.ertyu.engine.BackgroundPrefs.path.collectAsState()
    val bgScrim by com.ertyu.engine.BackgroundPrefs.scrim.collectAsState()
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val ok = com.ertyu.engine.BackgroundPrefs.setImage(context, uri)
            vm.showToast(if (ok) "背景图片已设置" else "无法读取所选图片")
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (bgPath.isBlank()) "未设置自定义背景" else "已设置自定义背景",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "选择一张图片铺在整个 App 底部，各界面生效",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { pickBg.launch("image/*") }) { Text("选择") }
        if (bgPath.isNotBlank()) {
            TextButton(onClick = {
                com.ertyu.engine.BackgroundPrefs.clear(context)
                vm.showToast("已清除背景图片")
            }) { Text("清除") }
        }
    }
    if (bgPath.isNotBlank()) {
        Text(
            "背景遮罩 ${bgScrim}%（越大越接近主题底色、文字越清楚）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = bgScrim.toFloat(),
            onValueChange = { v -> com.ertyu.engine.BackgroundPrefs.setScrim(context, v.toInt()) },
            valueRange = 0f..100f,
            steps = 19,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Spacer(Modifier.height(12.dp))
    Text("主题包", style = MaterialTheme.typography.titleSmall)
    val exportPack = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = vm.exportThemePack(context, uri)
            vm.showToast(if (ok) "主题包已导出" else "导出失败")
        }
    }
    val importPack = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val ok = vm.importThemePack(context, uri)
            vm.showToast(if (ok) "主题包已导入" else "导入失败：不是有效的主题包")
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("导出 / 导入主题包", style = MaterialTheme.typography.bodyLarge)
            Text(
                "把当前外观（深浅、强调色、Material You、密度、背景图）存成 .json 分享，或导入别人的主题",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = {
            val name = "eyu-theme-" +
                java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.getDefault())
                    .format(java.util.Date()) + ".json"
            exportPack.launch(name)
        }) { Text("导出") }
        TextButton(onClick = {
            importPack.launch(arrayOf("application/json", "text/plain", "*/*"))
        }) { Text("导入") }
    }
}
