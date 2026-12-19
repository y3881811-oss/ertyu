package com.ertyu.engine

import android.content.Context
import android.util.Base64
import com.ertyu.model.NumberPosition
import com.ertyu.model.RenamePreset
import com.ertyu.model.RenamePresetHolder

/**
 * 批量重命名规则预设持久化，独立 prefs。
 * 每条 Base64 编码 11 个字段（\u0001 分隔），避免分隔符冲突。
 * 首次使用注入 3 个常用内置预设。
 */
object RenamePresetStore {
    private const val PREF = "eyu_rename_presets"
    private const val KEY = "items"
    private const val KEY_INIT = "initialized"
    private const val MAX = 60

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (!sp.getBoolean(KEY_INIT, false)) {
            save(context, BUILT_IN)
            sp.edit().putBoolean(KEY_INIT, true).apply()
            return
        }
        try {
            RenamePresetHolder.items.value = (sp.getString(KEY, "") ?: "")
                .lines().mapNotNull { decode(it) }.take(MAX)
        } catch (_: Exception) {
            RenamePresetHolder.items.value = BUILT_IN
        }
    }

    fun save(context: Context, list: List<RenamePreset>) {
        val limited = list.take(MAX)
        RenamePresetHolder.items.value = limited
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, limited.joinToString("\n") { encode(it) }).apply()
    }

    fun add(context: Context, preset: RenamePreset) {
        val list = RenamePresetHolder.items.value.filterNot { it.name == preset.name } + preset
        save(context, list)
    }

    fun remove(context: Context, name: String) {
        save(context, RenamePresetHolder.items.value.filterNot { it.name == name })
    }

    private val BUILT_IN = listOf(
        RenamePreset("去除空格", findText = " ", replaceText = ""),
        RenamePreset("照片按序号", useNumbering = true, numberStart = 1, numberStep = 1,
            numberDigits = 3, numberPosition = NumberPosition.SUFFIX),
        RenamePreset("加前缀_序号", prefix = "IMG_", useNumbering = true,
            numberStart = 1, numberStep = 1, numberDigits = 3,
            numberPosition = NumberPosition.SUFFIX)
    )

    private fun encode(p: RenamePreset): String {
        val plain = listOf(
            p.name, p.prefix, p.suffix, p.findText, p.replaceText,
            if (p.useRegex) "1" else "0", if (p.useNumbering) "1" else "0",
            p.numberStart.toString(), p.numberStep.toString(), p.numberDigits.toString(),
            p.numberPosition.name
        ).joinToString("\u0001")
        return Base64.encodeToString(plain.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun decode(line: String): RenamePreset? = try {
        val p = String(Base64.decode(line, Base64.NO_WRAP), Charsets.UTF_8).split("\u0001")
        if (p.size < 11) null else RenamePreset(
            name = p[0], prefix = p[1], suffix = p[2], findText = p[3], replaceText = p[4],
            useRegex = p[5] == "1", useNumbering = p[6] == "1",
            numberStart = p[7].toIntOrNull() ?: 1,
            numberStep = p[8].toIntOrNull() ?: 1,
            numberDigits = p[9].toIntOrNull() ?: 2,
            numberPosition = runCatching { NumberPosition.valueOf(p[10]) }
                .getOrDefault(NumberPosition.SUFFIX)
        )
    } catch (_: Exception) {
        null
    }
}
