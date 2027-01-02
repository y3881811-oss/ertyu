@file:Suppress("UNUSED_RETURN_VALUE","DEPRECATION")
package com.ertyu

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.focusable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.ertyu.engine.ApkInstaller
import com.ertyu.engine.PackageChangeMonitor
import com.ertyu.engine.PermissionHelper

/** 解码自定义背景图并降采样，避免大图 OOM */
private fun loadBackgroundBitmap(path: String): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        null
    } else {
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 3200) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(path, opts)
    }
} catch (_: Throwable) {
    null
}

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            vm.initDefaultDirs()
        }
    }

    private val installReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ApkInstaller.ACTION_INSTALL_RESULT) return
            val status = intent.getIntExtra(
                android.content.pm.PackageInstaller.EXTRA_STATUS, -1
            )
            if (status == android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION) {
                @Suppress("DEPRECATION")
                val confirmIntent = intent.getParcelableExtra<Intent>(android.content.Intent.EXTRA_INTENT)
                if (confirmIntent != null) {
                    try { startActivity(confirmIntent) } catch (_: Throwable) {}
                }
            } else {
                // 把系统安装结果转给 ViewModel，用于结束“提交安装”等待
                val msg = intent.getStringExtra(android.content.pm.PackageInstaller.EXTRA_STATUS_MESSAGE)
                com.ertyu.model.InstallResultHolder.events.tryEmit(
                    com.ertyu.model.InstallResultEvent(status, msg)
                )
            }
        }
    }

    /** 桌面快捷方式：带目录路径进来就直接打开 */
    private fun handleOpenDirIntent(intent: Intent?) {
        // 小组件点击：打开指定目录
        intent?.getStringExtra("widget_dir")?.takeIf { it.isNotBlank() }?.let { path ->
            window.decorView.postDelayed({
                try {
                    vm.openDirectory(true, android.net.Uri.fromFile(java.io.File(path)))
                } catch (_: Throwable) {}
            }, 400L)
        }
        val dir = intent?.getStringExtra(com.ertyu.engine.ShortcutHelper.EXTRA_OPEN_DIR) ?: return
        if (dir.isBlank()) return
        window.decorView.postDelayed({
            try {
                vm.openDirectory(true, android.net.Uri.fromFile(java.io.File(dir)))
            } catch (_: Throwable) {}
        }, 400L)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.ertyu.engine.ThemePackStore.init(this)

        val filter = IntentFilter(ApkInstaller.ACTION_INSTALL_RESULT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(installReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(installReceiver, filter)
        }

        PackageChangeMonitor.start(this)
        handleOpenDirIntent(intent)
        // 作为文件选择器被别的 App 调用
        if (intent?.action == Intent.ACTION_GET_CONTENT || intent?.action == Intent.ACTION_OPEN_DOCUMENT) {
            com.ertyu.model.PickerState.active.value = true
            com.ertyu.model.PickerState.allowMultiple = intent.flags and
                Intent.FLAG_GRANT_READ_URI_PERMISSION != 0 && intent.action == Intent.ACTION_OPEN_DOCUMENT
        }

        setContent {
            val settings by vm.settingsState.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.themeMode) {
                1 -> false
                2 -> true
                else -> systemDark
            }
            val accent = com.ertyu.ui.AccentPalette.colorOf(settings.accentColor)
            val pack by com.ertyu.engine.ThemePackStore.data.collectAsState()
            val splashShown by com.ertyu.engine.ThemePackStore.splashShown.collectAsState()
            val packPalette = pack?.palette(dark)
            val baseScheme = when {
                packPalette != null -> com.ertyu.ui.ThemePackColors.apply(
                    if (dark) darkColorScheme() else lightColorScheme(),
                    packPalette,
                    dark
                )
                settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
                settings.customPrimary != 0L -> com.ertyu.ui.ThemeColors.withCustomPrimary(
                    if (dark) darkColorScheme(primary = accent) else lightColorScheme(primary = accent),
                    settings.customPrimary,
                    dark
                )
                dark -> darkColorScheme(primary = accent)
                else -> lightColorScheme(primary = accent)
            }
            val textScheme = if (settings.textColor != 0L) {
                com.ertyu.ui.ThemeColors.withTextColor(baseScheme, settings.textColor)
            } else {
                baseScheme
            }
            val themedScheme = com.ertyu.ui.ThemePackColors.withPanelAlpha(textScheme, settings.panelAlpha)
            val buttonShape = when (settings.buttonShape) {
                1 -> RoundedCornerShape(12.dp)
                2 -> RoundedCornerShape(8.dp)
                3 -> RoundedCornerShape(0.dp)
                else -> CircleShape
            }
            // 自定义背景图片：图片铺在根布局底层，主题的 background 变透明让各屏透出来
            val userBgPath by com.ertyu.engine.BackgroundPrefs.path.collectAsState()
            val bgPath = pack?.backgroundFile ?: userBgPath
            val bgScrim by com.ertyu.engine.BackgroundPrefs.scrim.collectAsState()
            val bgBitmap by produceState<Bitmap?>(initialValue = null, bgPath) {
                value = if (bgPath.isBlank()) null else withContext(Dispatchers.IO) {
                    loadBackgroundBitmap(bgPath)
                }
            }
            val hasBg = bgBitmap != null
            val colorScheme = if (hasBg) themedScheme.copy(background = Color.Transparent) else themedScheme
            val shapes = com.ertyu.ui.AppThemeExtras.shapes(settings.cornerStyle)
            val typography = com.ertyu.ui.AppThemeExtras.typography(
                settings.fontFamilyStyle, settings.fontScale, pack?.fontFile
            )
            val buttonGradient = packPalette?.takeIf { it.hasGradient }?.let { p ->
                val c1 = Color(p.gradientStart)
                val c2 = Color(p.gradientEnd)
                val content = if ((c1.luminance() + c2.luminance()) / 2f > 0.55f) {
                    Color(0xFF1B1B1B)
                } else {
                    Color(0xFFFFFFFF)
                }
                com.ertyu.ui.AppButtonGradient(
                    androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2)),
                    content
                )
            }
            androidx.compose.runtime.SideEffect {
                try {
                    window.statusBarColor = baseScheme.background.toArgb()
                    window.navigationBarColor = baseScheme.background.toArgb()
                    val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !dark
                    controller.isAppearanceLightNavigationBars = !dark
                } catch (_: Throwable) {
                }
            }
            // 硬件键盘快捷键（平板/外接键盘）：F5 刷新、Ctrl+H 隐藏文件、Ctrl+G 网格
            val keyFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { try { keyFocus.requestFocus() } catch (_: Throwable) {} }
            LaunchedEffect(Unit) {
                com.ertyu.pickResult.collect { picked ->
                    if (picked != null) {
                        val result = Intent().apply {
                            data = picked.uri
                            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                        }
                        setResult(RESULT_OK, result)
                        finish()
                    }
                }
            }

            // 到期备份任务在启动时跑一次
            LaunchedEffect(Unit) { try { vm.runDueBackups() } catch (_: Throwable) {} }
            // 应用图标风格（上次设置可能与 alias 状态不一致，启动时校正）
            LaunchedEffect(settings.appIcon) {
                com.ertyu.engine.AppIcons.apply(applicationContext, settings.appIcon)
            }
            // 应用锁：启动时校验
            LaunchedEffect(Unit) {
                if (com.ertyu.engine.AppLockEngine.isEnabled(this@MainActivity)) {
                    com.ertyu.model.AppLockHolder.state.value = com.ertyu.model.AppLockState(locked = true)
                }
            }
            fun handleShortcut(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
                if (event.type != KeyEventType.KeyDown) return false
                if (event.isCtrlPressed) {
                    return when (event.key) {
                        Key.H -> { vm.setShowHiddenDefault(!settings.showHiddenByDefault); true }
                        Key.G -> { vm.toggleGridMode(); true }
                        else -> false
                    }
                }
                return when (event.key) {
                    Key.F5 -> { vm.refresh(true); vm.refresh(false); true }
                    else -> false
                }
            }

            MaterialTheme(
                colorScheme = colorScheme,
                shapes = shapes,
                typography = typography
            ) {
                CompositionLocalProvider(
                    com.ertyu.ui.LocalListDensity provides settings.listDensity,
                    com.ertyu.ui.LocalAppButtonShape provides buttonShape,
                    com.ertyu.ui.LocalAppButtonStyle provides settings.buttonStyle,
                    com.ertyu.ui.LocalTopBarCenterTitle provides settings.topBarCenter,
                    com.ertyu.ui.LocalAppButtonGradient provides buttonGradient
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = if (hasBg) Color.Transparent else colorScheme.surface,
                        contentColor = themedScheme.onBackground
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            val bmp = bgBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(baseScheme.background.copy(alpha = bgScrim / 100f))
                                )
                            }
                            com.ertyu.ui.ThemeEffects(settings.effectStyle)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(keyFocus)
                                    .focusable()
                                    .onPreviewKeyEvent { handleShortcut(it) }
                            ) {
                                AppRoot(vm)
                                MemoryOverlay(vm)
                            }
                            val illustrationPath = pack?.illustration
                            if (!splashShown && illustrationPath != null) {
                                com.ertyu.ui.ThemeSplash(pack?.name ?: "EYU", illustrationPath) {
                                    com.ertyu.engine.ThemePackStore.splashShown.value = true
                                }
                            }
                        }
                    }
                }
            }
        }
        vm.loadSettings()
        requestStorageThenLoad()
        collectSharedFiles(intent)

        // ===== 通知权限请求：移到 onCreate 内部 =====
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        collectSharedFiles(intent)
        handleOpenDirIntent(intent)
        if (intent.action == Intent.ACTION_GET_CONTENT || intent.action == Intent.ACTION_OPEN_DOCUMENT) {
            com.ertyu.model.PickerState.active.value = true
        }
    }

    /** 处理「分享到 EYU文件管理器」/ 打开方式传入的文件 */
    private fun collectSharedFiles(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

        val uris = ArrayList<android.net.Uri>()
        @Suppress("DEPRECATION")
        val single = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
        if (single != null) uris.add(single)
        @Suppress("DEPRECATION")
        val multiple = intent.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM)
        multiple?.forEach { if (!uris.contains(it)) uris.add(it) }
        if (uris.isEmpty()) return

        com.ertyu.model.IncomingShareHolder.uris.value = uris
        vm.showToast("收到 ${uris.size} 个文件，正在导入…")
    }

    override fun onDestroy() {
        try { unregisterReceiver(installReceiver) } catch (_: Throwable) {}
        PackageChangeMonitor.stop(this)
        super.onDestroy()
    }

    private fun requestStorageThenLoad() {
        val perms = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        val allGranted = perms.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            vm.initDefaultDirs()
            checkAndroid11Permission()
        } else {
            permissionLauncher.launch(perms)
        }
    }

    private fun checkAndroid11Permission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!PermissionHelper.hasManageExternalStoragePermission()) {
                PermissionHelper.requestManageExternalStoragePermission(this)
            }
        }
    }
    override fun onStop() {
        super.onStop()
        if (com.ertyu.engine.AppLockEngine.isEnabled(this)) {
            com.ertyu.model.AppLockHolder.state.value = com.ertyu.model.AppLockState(locked = true)
        }
    }

}
