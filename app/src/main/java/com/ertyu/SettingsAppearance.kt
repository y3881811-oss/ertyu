package com.ertyu

import com.ertyu.TextButton

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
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
        ColorPickerDialog(
            title = "自定义主题色",
            initialArgb = customPrimary,
            onDismiss = { colorDialog = false },
            onApply = {
                vm.setCustomPrimary(it)
                colorDialog = false
                vm.showToast("已应用自定义主题色")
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
    Text("界面风格预设", style = MaterialTheme.typography.titleSmall)
    Text(
        "一键设置圆角、按钮形状/风格、列表密度与字体（不改颜色与背景）",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = { vm.applyStylePreset(0) }) { Text("标准") }
        TextButton(onClick = { vm.applyStylePreset(1) }) { Text("简约") }
        TextButton(onClick = { vm.applyStylePreset(2) }) { Text("圆润") }
    }
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = { vm.applyStylePreset(3) }) { Text("经典") }
        TextButton(onClick = { vm.applyStylePreset(4) }) { Text("科技") }
    }

    Spacer(Modifier.height(8.dp))
    Text("全局圆角", style = MaterialTheme.typography.titleSmall)
    listOf(0 to "标准（默认）", 1 to "小圆角", 2 to "直角", 3 to "大圆角").forEach { (v, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setCornerStyle(v) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.cornerStyle == v, onClick = { vm.setCornerStyle(v) })
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(8.dp))
    Text("字体风格", style = MaterialTheme.typography.titleSmall)
    listOf(0 to "系统默认", 1 to "等宽", 2 to "衬线").forEach { (v, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setFontFamilyStyle(v) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.fontFamilyStyle == v, onClick = { vm.setFontFamilyStyle(v) })
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(8.dp))
    Text("字号缩放 ${settings.fontScale}%", style = MaterialTheme.typography.titleSmall)
    Slider(
        value = settings.fontScale.toFloat(),
        onValueChange = { vm.setFontScale(it.toInt()) },
        valueRange = 85f..130f,
        steps = 8,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(Modifier.height(8.dp))
    Text("文字颜色", style = MaterialTheme.typography.titleSmall)
    var textColorDialog by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    if (settings.textColor != 0L) Color(settings.textColor)
                    else MaterialTheme.colorScheme.onSurface
                )
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (settings.textColor == 0L) "跟随主题默认" else "已自定义",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "改正文/标题等文字颜色，次要文字自动淡化",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { textColorDialog = true }) { Text("调色") }
        if (settings.textColor != 0L) {
            TextButton(onClick = { vm.setTextColor(0L) }) { Text("恢复") }
        }
    }
    if (textColorDialog) {
        ColorPickerDialog(
            title = "文字颜色",
            initialArgb = settings.textColor,
            onDismiss = { textColorDialog = false },
            onApply = {
                vm.setTextColor(it)
                textColorDialog = false
                vm.showToast("已应用文字颜色")
            }
        )
    }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("标题栏标题居中", style = MaterialTheme.typography.bodyLarge)
            Text(
                "各页面顶部标题居中显示",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = settings.topBarCenter, onCheckedChange = { vm.setTopBarCenter(it) })
    }

    Spacer(Modifier.height(8.dp))
    Text("应用图标", style = MaterialTheme.typography.titleSmall)
    Text(
        "切换桌面启动器图标（切换后桌面图标可能延迟几秒更新）",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    com.ertyu.engine.AppIcons.labels.forEachIndexed { index, label ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setAppIcon(index) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.appIcon == index, onClick = { vm.setAppIcon(index) })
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
    Text("界面动效", style = MaterialTheme.typography.titleSmall)
    listOf(0 to "关闭", 1 to "花瓣飘落", 2 to "星光闪烁", 3 to "花瓣 + 星光").forEach { (v, label) ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setEffectStyle(v) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = settings.effectStyle == v, onClick = { vm.setEffectStyle(v) })
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }

    Spacer(Modifier.height(8.dp))
    Text("面板不透明度 ${settings.panelAlpha}%", style = MaterialTheme.typography.titleSmall)
    Text(
        "有背景图时让卡片 / 对话框 / 抽屉半透明，透出背景",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Slider(
        value = settings.panelAlpha.toFloat(),
        onValueChange = { vm.setPanelAlpha(it.toInt()) },
        valueRange = 40f..100f,
        steps = 11,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(Modifier.height(12.dp))
    Text("主题包（角色主题）", style = MaterialTheme.typography.titleSmall)
    val packData by com.ertyu.engine.ThemePackStore.data.collectAsState()
    val exportPack = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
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
    val active = packData
    if (active != null) {
        val previewBmp by produceState<android.graphics.Bitmap?>(null, active.preview) {
            value = if (active.preview == null) {
                null
            } else {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.ertyu.engine.ThemePackStore.loadPreviewBitmap(active.preview)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bmp = previewBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("当前主题：${active.name}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    listOfNotNull(
                        if (active.light != null || active.dark != null) "双套调色板" else null,
                        if (active.font != null) "自定义字体" else null,
                        if (active.background != null) "背景图" else null,
                        if (active.preview != null) "预览图" else null
                    ).joinToString(" · ").ifBlank { "仅设置" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = {
                removeThemePack(context)
                vm.showToast("已移除主题包")
            }) { Text("移除") }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("主题画廊", style = MaterialTheme.typography.bodyLarge)
            Text(
                "查看已导入的主题包预览并一键切换",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { ThemeGalleryHolder.visible.value = true }) { Text("打开") }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (active == null) "导出 / 导入主题包" else "导出 / 导入其他主题包",
                style = MaterialTheme.typography.bodyLarge)
            Text(
                "zip 主题包（.eyu-theme）：浅/深调色板、渐变、圆角/按钮/字体/动效、背景图与素材；也兼容旧版 .json",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = {
            val name = "eyu-theme-" +
                java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.getDefault())
                    .format(java.util.Date()) + ".eyu-theme"
            exportPack.launch(name)
        }) { Text("导出") }
        TextButton(onClick = {
            importPack.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*"))
        }) { Text("导入") }
    }
}
