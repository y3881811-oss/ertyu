package com.ertyu.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** 主题包调色板（ARGB，0 = 未指定） */
data class ThemePalette(
    val primary: Long = 0L,
    val secondary: Long = 0L,
    val tertiary: Long = 0L,
    val background: Long = 0L,
    val surface: Long = 0L,
    val outline: Long = 0L,
    val text: Long = 0L,
    val gradientStart: Long = 0L,
    val gradientEnd: Long = 0L
) {
    val hasColors: Boolean
        get() = primary != 0L || secondary != 0L || tertiary != 0L ||
            background != 0L || surface != 0L || text != 0L || outline != 0L
    val hasGradient: Boolean get() = gradientStart != 0L && gradientEnd != 0L
}

/** 解析后的主题包（assets 已解析成绝对路径；缺失文件返回 null） */
data class ThemePackData(
    val name: String,
    val dir: String,
    val themeMode: Int? = null,
    val light: ThemePalette? = null,
    val dark: ThemePalette? = null,
    val background: String? = null,
    val illustration: String? = null,
    val font: String? = null,
    val preview: String? = null,
    val effects: String? = null,
    val panelAlpha: Int? = null,
    val cornerStyle: Int? = null,
    val buttonShape: Int? = null,
    val buttonStyle: Int? = null,
    val fontFamilyStyle: Int? = null,
    val fontScale: Int? = null,
    val topBarCenter: Boolean? = null,
    val backgroundScrim: Int? = null,
    val appIcon: Int? = null
) {
    fun palette(darkMode: Boolean): ThemePalette? =
        (if (darkMode) (dark ?: light) else (light ?: dark))?.takeIf { it.hasColors }
    val backgroundFile: String? get() = background?.takeIf { File(it).isFile }
    val fontFile: String? get() = font?.takeIf { File(it).isFile }
    val previewFile: String? get() = preview?.takeIf { File(it).isFile }
    val hasGradient: Boolean get() = light?.hasGradient == true || dark?.hasGradient == true
}

/**
 * 角色主题包 v2：zip（theme.json + assets/），支持浅/深两套调色板、渐变、背景/立绘/字体/预览图。
 * 当前激活的主题包目录保存在 SharedPreferences。
 */
object ThemePackStore {
    private const val PREFS = "eyu_theme_pack_v2"
    private const val KEY_ACTIVE = "active_dir"
    const val THEME_FILE = "theme.json"
    const val MAX_ZIP_BYTES = 20L * 1024 * 1024

    val data = MutableStateFlow<ThemePackData?>(null)
    /** 主题启动页（立绘）是否已展示过（每次进程只显示一次） */
    val splashShown = MutableStateFlow(false)

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val dir = sp.getString(KEY_ACTIVE, "").orEmpty()
        if (dir.isBlank()) return
        val d = parse(dir)
        if (d != null) data.value = d else sp.edit().remove(KEY_ACTIVE).apply()
    }

    fun parse(dir: String): ThemePackData? {
        return try {
            val root = File(dir)
            val jsonFile = File(root, THEME_FILE)
            if (!jsonFile.isFile) return null
            val json = JSONObject(jsonFile.readText(Charsets.UTF_8))
            if (json.optString("format") != "eyu-theme") return null
            val assets = json.optJSONObject("assets") ?: JSONObject()
            fun assetPath(key: String): String? {
                val name = assets.optString(key, "")
                if (name.isBlank()) return null
                val clean = name.replace('\\', '/').trimStart('/')
                if (clean.contains("..")) return null
                val f = File(root, clean)
                return if (f.isFile) f.absolutePath else null
            }
            ThemePackData(
                name = json.optString("name", "未命名主题"),
                dir = root.absolutePath,
                themeMode = if (json.has("themeMode")) json.optInt("themeMode", 0) else null,
                light = parsePalette(json.optJSONObject("light")),
                dark = parsePalette(json.optJSONObject("dark")),
                background = assetPath("background"),
                illustration = assetPath("illustration"),
                font = assetPath("font"),
                preview = assetPath("preview"),
                effects = json.optString("effects", "").takeIf { it.isNotBlank() },
                panelAlpha = if (json.has("panelAlpha")) json.optInt("panelAlpha", 100) else null,
                cornerStyle = if (json.has("cornerStyle")) json.optInt("cornerStyle", 0) else null,
                buttonShape = if (json.has("buttonShape")) json.optInt("buttonShape", 0) else null,
                buttonStyle = if (json.has("buttonStyle")) json.optInt("buttonStyle", 0) else null,
                fontFamilyStyle = if (json.has("fontFamilyStyle")) json.optInt("fontFamilyStyle", 0) else null,
                fontScale = if (json.has("fontScale")) json.optInt("fontScale", 100) else null,
                topBarCenter = if (json.has("topBarCenter")) json.optBoolean("topBarCenter", false) else null,
                backgroundScrim = if (json.has("backgroundScrim")) json.optInt("backgroundScrim", 60) else null,
                appIcon = if (json.has("appIcon")) AppIcons.idOf(json.optString("appIcon", "default")) else null
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun parsePalette(o: JSONObject?): ThemePalette? {
        if (o == null) return null
        val p = ThemePalette(
            primary = hexColor(o.optString("primary", "")),
            secondary = hexColor(o.optString("secondary", "")),
            tertiary = hexColor(o.optString("tertiary", "")),
            background = hexColor(o.optString("background", "")),
            surface = hexColor(o.optString("surface", "")),
            outline = hexColor(o.optString("outline", "")),
            text = hexColor(o.optString("text", "")),
            gradientStart = hexColor(o.optString("gradientStart", "")),
            gradientEnd = hexColor(o.optString("gradientEnd", ""))
        )
        return p.takeIf { it.hasColors || it.hasGradient }
    }

    /** 解析 #RGB / #RRGGBB / #AARRGGBB 为 ARGB Long；失败返回 0 */
    fun hexColor(s: String?): Long {
        val raw = s?.trim().orEmpty().removePrefix("#")
        if (raw.isEmpty()) return 0L
        val v = try {
            raw.toLong(16)
        } catch (_: Exception) {
            return 0L
        }
        return when (raw.length) {
            6 -> v or 0xFF000000L
            8 -> v
            3 -> {
                val r = (v shr 8) and 0xF
                val g = (v shr 4) and 0xF
                val b = v and 0xF
                0xFF000000L or (r shl 20) or (r shl 16) or (g shl 12) or (g shl 8) or (b shl 4) or b
            }
            else -> 0L
        }
    }

    fun activate(context: Context, dir: String): Boolean {
        val d = parse(dir) ?: return false
        data.value = d
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE, dir).apply()
        return true
    }

    fun clear(context: Context) {
        data.value = null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_ACTIVE).apply()
    }

    /** 已导入的全部主题包（画廊用，按导入时间倒序） */
    fun listPacks(context: Context): List<ThemePackData> {
        val root = File(context.filesDir, "themes")
        if (!root.isDirectory) return emptyList()
        return try {
            root.listFiles()
                ?.filter { it.isDirectory && File(it, THEME_FILE).isFile }
                ?.sortedByDescending { it.lastModified() }
                ?.mapNotNull { parse(it.absolutePath) }
                ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /** 导入 zip 主题包（theme.json + assets/）。成功返回 true。 */
    fun importZip(context: Context, input: InputStream): Boolean {
        val root = File(context.filesDir, "themes")
        val dir = File(root, "t" + System.currentTimeMillis())
        if (!dir.mkdirs()) return false
        var total = 0L
        try {
            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry = zis.nextEntry
                var count = 0
                while (entry != null) {
                    count++
                    if (count > 300) throw IllegalStateException("too many entries")
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    if (!entry.isDirectory) {
                        if (name.contains("..")) throw IllegalStateException("bad name")
                        val allowed = name == THEME_FILE || name.startsWith("assets/")
                        if (!allowed) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }
                        val out = File(dir, name)
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = zis.read(buf)
                                if (n < 0) break
                                total += n
                                if (total > MAX_ZIP_BYTES) throw IllegalStateException("too big")
                                fos.write(buf, 0, n)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            if (!File(dir, THEME_FILE).isFile) throw IllegalStateException("no theme.json")
            if (!activate(context, dir.absolutePath)) throw IllegalStateException("bad theme")
            // 保留已导入的多个主题包（供主题画廊一键切换），只限制总数 <= 30
            try {
                val dirs = root.listFiles()?.filter { it.isDirectory }?.sortedBy { it.lastModified() } ?: emptyList()
                if (dirs.size > 30) {
                    dirs.take(dirs.size - 30).forEach {
                        if (it.absolutePath != dir.absolutePath) it.deleteRecursively()
                    }
                }
            } catch (_: Exception) {
            }
            return true
        } catch (_: Throwable) {
            try { dir.deleteRecursively() } catch (_: Exception) {}
            return false
        }
    }

    /** 删除 theme 目录（仅限 filesDir/themes 下的目录） */
    fun deletePackDir(context: Context, dir: String) {
        if (dir.isBlank()) return
        try {
            val f = File(dir).canonicalFile
            val root = File(context.filesDir, "themes").canonicalFile
            if (f.path.startsWith(root.path) && f != root) f.deleteRecursively()
        } catch (_: Exception) {
        }
    }

    fun loadPreviewBitmap(path: String?, max: Int = 480): Bitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > max || bounds.outHeight / sample > max) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Throwable) {
            null
        }
    }
}
