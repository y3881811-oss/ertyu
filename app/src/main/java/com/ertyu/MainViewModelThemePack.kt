package com.ertyu

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.ertyu.engine.BackgroundPrefs
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 主题包（.json）导入导出（独立新文件）。
 * 包含：深浅模式、强调色索引、Material You 动态取色、列表密度、背景遮罩、背景图（base64，≤4MB）。
 */
object ThemePack {
    const val FORMAT = "eyu-theme"
    const val VERSION = 1
    const val BG_FILE = "custom_background.img"
    const val MAX_BACKGROUND_BYTES = 4L * 1024 * 1024
    const val MAX_IMPORT_BYTES = 8L * 1024 * 1024
}

fun MainViewModel.exportThemePack(context: Context, uri: Uri): Boolean {
    return try {
        val s = _settingsState.value
        val json = JSONObject()
        json.put("format", ThemePack.FORMAT)
        json.put("version", ThemePack.VERSION)
        json.put(
            "name",
            "EYU 主题 " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        )
        json.put("themeMode", s.themeMode)
        json.put("accentColor", s.accentColor)
        json.put("dynamicColor", s.dynamicColor)
        json.put("listDensity", s.listDensity)
        json.put("customPrimary", s.customPrimary)
        json.put("buttonShape", s.buttonShape)
        json.put("buttonStyle", s.buttonStyle)
        json.put("cornerStyle", s.cornerStyle)
        json.put("fontFamilyStyle", s.fontFamilyStyle)
        json.put("fontScale", s.fontScale)
        json.put("textColor", s.textColor)
        json.put("topBarCenter", s.topBarCenter)
        json.put("backgroundScrim", BackgroundPrefs.scrim.value)
        val bg = File(context.filesDir, ThemePack.BG_FILE)
        json.put(
            "backgroundImage",
            if (bg.isFile && bg.length() in 1..ThemePack.MAX_BACKGROUND_BYTES) {
                Base64.encodeToString(bg.readBytes(), Base64.NO_WRAP)
            } else {
                ""
            }
        )
        val out = context.contentResolver.openOutputStream(uri) ?: return false
        out.use { it.write(json.toString(2).toByteArray(Charsets.UTF_8)) }
        true
    } catch (_: Throwable) {
        false
    }
}

fun MainViewModel.importThemePack(context: Context, uri: Uri): Boolean {
    return try {
        val bytes = readLimited(context, uri, ThemePack.MAX_IMPORT_BYTES.toInt()) ?: return false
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
        true
    } catch (_: Throwable) {
        false
    }
}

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
