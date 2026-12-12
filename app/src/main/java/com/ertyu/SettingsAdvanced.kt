@file:Suppress("DEPRECATION")
package com.ertyu

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState          // ← 关键补充
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ertyu.engine.PermissionHelper

@Composable
fun SettingsAdvanced(vm: MainViewModel) {
    val context = LocalContext.current
    val settings by vm.settingsState.collectAsState()

    Spacer(Modifier.height(16.dp))
    SectionTitle("文件引擎")

    var engineMode by remember { mutableStateOf(settings.engineType) }
    val engines = listOf(
        "普通文件引擎（推荐）",
        "Shizuku 引擎（需授权）",
        "Root 引擎（需 Root）"
    )

    engines.forEachIndexed { index, label ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    engineMode = index
                    if (index == 1) {
                        if (!ShizukuManager.isAvailable()) {
                            vm.showToast("请先安装并启动 Shizuku")
                            return@clickable
                        }
                        if (!ShizukuManager.hasPermission()) {
                            ShizukuManager.requestPermission()
                            vm.showToast("请在弹窗中授权")
                            return@clickable
                        }
                    }
                    vm.switchEngine(index)
                }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = engineMode == index,
                onClick = {
                    engineMode = index
                    if (index == 1) {
                        if (!ShizukuManager.isAvailable()) {
                            vm.showToast("请先安装并启动 Shizuku")
                            return@RadioButton
                        }
                        if (!ShizukuManager.hasPermission()) {
                            ShizukuManager.requestPermission()
                            vm.showToast("请在弹窗中授权")
                            return@RadioButton
                        }
                    }
                    vm.switchEngine(index)
                }
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (index == 0) "无权限要求，最稳定"
                    else if (index == 1) "免 Root 访问受限目录 (Android 11+)"
                    else "完全控制文件系统",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && settings.engineType == 0) {
        Spacer(Modifier.height(8.dp))
        if (!PermissionHelper.hasManageExternalStoragePermission()) {
            Button(
                onClick = {
                    PermissionHelper.requestManageExternalStoragePermission(context)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("前往开启「所有文件访问权限」")
            }
        } else {
            Text(
                "已拥有「所有文件访问权限」",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    SectionTitle("编辑器自动保存")
    val autoSaveSec by com.ertyu.engine.EditorAutoSavePrefs.delaySeconds.collectAsState()
    Text("停止输入后多少秒自动保存（0 = 关闭）",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    Row {
        listOf(0, 1, 3, 5, 10, 30).forEach { sec ->
            FilterChip(
                selected = autoSaveSec == sec,
                onClick = { com.ertyu.engine.EditorAutoSavePrefs.set(context, sec) },
                label = { Text(if (sec == 0) "关闭" else "${sec}秒") },
                modifier = Modifier.padding(end = 6.dp)
            )
        }
    }

    Spacer(Modifier.height(16.dp))
    SectionTitle("排序")
    val naturalSort by com.ertyu.engine.NaturalSortPrefs.enabled.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable {
            com.ertyu.engine.NaturalSortPrefs.set(context, !naturalSort)
            vm.refresh(true); vm.refresh(false)
        }) {
        androidx.compose.material3.Switch(checked = naturalSort, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text("文件名自然排序", style = MaterialTheme.typography.bodyLarge)
            Text("file2 排在 file10 前面", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    Spacer(Modifier.height(16.dp))
    SectionTitle("应用锁")
    var pinInput by remember { mutableStateOf("") }
    val lockOn = com.ertyu.engine.AppLockEngine.isEnabled(context)
    if (lockOn) {
        Text("已开启应用锁", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        Button(onClick = {
            com.ertyu.engine.AppLockEngine.disable(context)
            vm.showToast("应用锁已关闭")
        }, modifier = Modifier.fillMaxWidth()) { Text("关闭应用锁") }
    } else {
        androidx.compose.material3.OutlinedSecureTextField(
            state = com.ertyu.rememberSecureField(initial = pinInput,
                onValueChange = { v -> pinInput = v.filter { c -> c.isDigit() }.take(8) },
                filter = { it.filter { c -> c.isDigit() }.take(8) }),
            label = { Text("设置 4-8 位 PIN") },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Button(onClick = {
            if (com.ertyu.engine.AppLockEngine.setPin(context, pinInput)) {
                pinInput = ""
                vm.showToast("应用锁已开启")
            } else vm.showToast("PIN 至少 4 位")
        }, enabled = pinInput.length >= 4, modifier = Modifier.fillMaxWidth()) { Text("开启应用锁") }
    }

    Spacer(Modifier.height(16.dp))
    SectionTitle("目录自动刷新")
    val autoRefresh by com.ertyu.engine.DirWatcher.enabled.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable {
            val next = !autoRefresh
            com.ertyu.engine.DirWatcher.enabled.value = next
            if (next) com.ertyu.engine.DirWatcher.start(vm)
            else com.ertyu.engine.DirWatcher.stop()
        }) {
        androidx.compose.material3.Switch(checked = autoRefresh, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text("自动刷新目录", style = MaterialTheme.typography.bodyLarge)
            Text("每 3 秒检查外部变化，保留选择状态", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

}