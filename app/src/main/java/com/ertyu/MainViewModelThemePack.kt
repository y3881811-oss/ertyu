package com.ertyu

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.toArgb
import com.ertyu.engine.BackgroundPrefs
import com.ertyu.engine.ThemePackStore
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 主题包 v2（.eyu-theme = zip）：
 * theme.json（浅/深两套调色板、渐变、圆角/按钮/字体/动效/透明度）+ assets/（背景图、字体、立绘、预览图）。
 * 导入同时兼容旧版 .json 主题包。
 */
object ThemePack {
    const val FORMAT = "eyu-theme"
    const val VERSION = 2
    const val BG_FILE = "custom_background.img"
    const val MAX_BACKGROUND_BYTES = 4L * 1024 * 1024
    const val MAX_IMPORT_BYTES = 20L * 1024 * 1024
}

fun MainViewModel.exportThemePack(context: Context, uri: Uri): Boolean {
    return try {
        val out = context.contentResolver.openOutputStream(uri) ?: return false
        val active = ThemePackStore.data.value
        val activeDir = active?.dir?.let { File(it) }
        if (activeDir != null && File(activeDir, ThemePackStore.THEME_FILE).isFile) {
            // 已应用主题包：原样打包（保留调色板/字体/素材），再补上用户背景图设置
            ZipOutputStream(out).use { zos ->
                File(activeDir, ThemePackStore.THEME_FILE).inputStream().use { ins ->
                    zos.putNextEntry(ZipEntry(ThemePackStore.THEME_FILE))
                    ins.copyTo(zos)
                    zos.closeEntry()
                }
                val assetsDir = File(activeDir, "assets")
                if (assetsDir.isDirectory) {
                    assetsDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(activeDir).path.replace('\\', '/')
                        zos.putNextEntry(ZipEntry(rel))
                        f.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                } else {
                    // 没有 assets 目录时把背景图也带上
                    val bg = File(context.filesDir, ThemePack.BG_FILE)
                    if (bg.isFile && bg.length() in 1..ThemePack.MAX_BACKGROUND_BYTES) {
                        zos.putNextEntry(ZipEntry("assets/background.img"))
                        bg.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            return true
        }
        // 没有主题包：把当前设置导出成 v2 包（含背景图）
        val s = _settingsState.value
        val json = JSONObject()
        json.put("format", ThemePack.FORMAT)
        json.put("version", ThemePack.VERSION)
        json.put("name", "EYU 主题 " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()))
        json.put("themeMode", s.themeMode)
        json.put("accentColor", s.accentColor)
        json.put("dynamicColor", s.dynamicColor)
        json.put("listDensity", s.listDensity)
        json.put("buttonShape", s.buttonShape)
        json.put("buttonStyle", s.buttonStyle)
        json.put("cornerStyle", s.cornerStyle)
        json.put("fontFamilyStyle", s.fontFamilyStyle)
        json.put("fontScale", s.fontScale)
        json.put("topBarCenter", s.topBarCenter)
        json.put("backgroundScrim", BackgroundPrefs.scrim.value)
        json.put("effects", effectName(s.effectStyle))
        json.put("panelAlpha", s.panelAlpha)
        json.put("appIcon", com.ertyu.engine.AppIcons.nameOf(s.appIcon))
        val primary = if (s.customPrimary != 0L) {
            s.customPrimary
        } else {
            com.ertyu.ui.AccentPalette.colorOf(s.accentColor).toArgb().toLong() and 0xFFFFFFFFL
        }
        json.put("light", JSONObject().apply {
            put("primary", hexArgb(primary))
            put("background", "#FFFFFFFF")
            put("surface", "#FFFFFFFF")
            put("text", if (s.textColor != 0L) hexArgb(s.textColor) else "#FF1B1B1F")
            put("outline", "#FFB9B4C2")
        })
        json.put("dark", JSONObject().apply {
            put("primary", hexArgb(primary))
            put("background", "#FF121016")
            put("surface", "#FF1B1820")
            put("text", if (s.textColor != 0L) hexArgb(s.textColor) else "#FFE6E1E5")
            put("outline", "#FF4A4453")
        })
        val bg = File(context.filesDir, ThemePack.BG_FILE)
        val hasBg = bg.isFile && bg.length() in 1..ThemePack.MAX_BACKGROUND_BYTES
        val assets = JSONObject()
        if (hasBg) assets.put("background", "assets/background.img")
        json.put("assets", assets)
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry(ThemePackStore.THEME_FILE))
            zos.write(json.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            if (hasBg) {
                zos.putNextEntry(ZipEntry("assets/background.img"))
                bg.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        true
    } catch (_: Throwable) {
        false
    }
}

fun MainViewModel.importThemePack(context: Context, uri: Uri): Boolean {
    return try {
        val bytes = readLimited(context, uri, ThemePack.MAX_IMPORT_BYTES.toInt()) ?: return false
        // zip 主题包（v2）：文件头 "PK"
        if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            if (!ThemePackStore.importZip(context, ByteArrayInputStream(bytes))) return false
            applyPackSettings(context)
            return true
        }
        // 旧版 JSON 主题包（v1）
        val json = JSONObject(String(bytes, Charsets.UTF_8))
        if (json.optString("format") != ThemePack.FORMAT) return false
        if (json.has("themeMode")) setThemeMode(json.optInt("themeMode", 0))
        if (json.has("accentColor")) setAccentColor(json.optInt("accentColor", 0))
        if (json.has("dynamicColor")) setDynamicColor(json.optBoolean("dynamicColor", false))
        if (json.has("listDensity")) setListDensity(json.optInt("listDensity", 1))
        if (json.has("customPrimary")) setCustomPrimary(json.optLong("customPrimary", 0L))
        if (json.has("buttonShape")) setButtonShape(json.optInt("buttonShape", 0))
        if (json.has("buttonStyle")) setButtonStyle(json.optInt("buttonStyle", 0))
        if (json.has("cornerStyle")) setCornerStyle(json.optInt("cornerStyle", 0))
        if (json.has("fontFamilyStyle")) setFontFamilyStyle(json.optInt("fontFamilyStyle", 0))
        if (json.has("fontScale")) setFontScale(json.optInt("fontScale", 100))
        if (json.has("textColor")) setTextColor(json.optLong("textColor", 0L))
        if (json.has("topBarCenter")) setTopBarCenter(json.optBoolean("topBarCenter", false))
        if (json.has("effects")) setEffectStyle(effectId(json.optString("effects", "none")))
        if (json.has("panelAlpha")) setPanelAlpha(json.optInt("panelAlpha", 100))
        if (json.has("backgroundScrim")) BackgroundPrefs.setScrim(context, json.optInt("backgroundScrim", 60))
        if (json.has("backgroundImage")) {
            val b64 = json.optString("backgroundImage", "")
            if (b64.isEmpty()) {
                BackgroundPrefs.clear(context)
            } else {
                val bgBytes = Base64.decode(b64, Base64.DEFAULT)
                if (bgBytes.isEmpty() || bgBytes.size > ThemePack.MAX_IMPORT_BYTES) return false
                BackgroundPrefs.setImageBytes(context, bgBytes)
            }
        }
        // 旧包没有调色板：清掉之前的主题包
        removeThemePack(context)
        true
    } catch (_: Throwable) {
        false
    }
}

/** 主题包导入后把其中的设置项应用到当前设置（调色板/字体等由 MainActivity 读取 ThemePackStore） */
private fun MainViewModel.applyPackSettings(context: Context) {
    val d = ThemePackStore.data.value ?: return
    d.themeMode?.let { setThemeMode(it) }
    d.cornerStyle?.let { setCornerStyle(it) }
    d.buttonShape?.let { setButtonShape(it) }
    d.buttonStyle?.let { setButtonStyle(it) }
    d.fontFamilyStyle?.let { setFontFamilyStyle(it) }
    d.fontScale?.let { setFontScale(it) }
    d.topBarCenter?.let { setTopBarCenter(it) }
    d.backgroundScrim?.let { BackgroundPrefs.setScrim(context, it) }
    d.panelAlpha?.let { setPanelAlpha(it) }
    d.effects?.let { setEffectStyle(effectId(it)) }
    d.appIcon?.let { setAppIcon(it) }
    if (d.light != null || d.dark != null) {
        // 调色板接管配色，避免旧的单色/动态取色盖住
        setCustomPrimary(0L)
        setTextColor(0L)
        setDynamicColor(false)
    }
}

/** 主题画廊一键切换：激活指定目录里的主题包并应用其设置 */
fun MainViewModel.activateThemePack(context: Context, dir: String): Boolean {
    if (!ThemePackStore.activate(context, dir)) return false
    applyPackSettings(context)
    return true
}

/** 移除当前主题包（同时删掉它的素材目录） */
fun removeThemePack(context: Context) {
    val d = ThemePackStore.data.value
    ThemePackStore.clear(context)
    if (d != null) ThemePackStore.deletePackDir(context, d.dir)
}

private fun effectName(style: Int): String = when (style) {
    1 -> "petals"
    2 -> "stars"
    3 -> "both"
    else -> "none"
}

private fun effectId(name: String): Int = when (name.lowercase()) {
    "petals" -> 1
    "stars" -> 2
    "both" -> 3
    else -> 0
}

private fun hexArgb(argb: Long): String =
    "#" + (argb and 0xFFFFFFFFL).toString(16).uppercase().padStart(8, '0')

private fun readLimited(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    return try {
        input.use { ins ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    } catch (_: Exception) {
        null
    }
}
