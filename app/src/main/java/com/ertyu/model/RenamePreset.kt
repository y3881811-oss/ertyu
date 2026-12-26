package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 一条批量重命名规则预设：保存 BatchRenameState 里除 targets/previews 外的全部规则字段 */
data class RenamePreset(
    val name: String,
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val useRegex: Boolean = false,
    val useNumbering: Boolean = false,
    val numberStart: Int = 1,
    val numberStep: Int = 1,
    val numberDigits: Int = 2,
    val numberPosition: NumberPosition = NumberPosition.SUFFIX
) {
    val summary: String
        get() = buildString {
            if (prefix.isNotBlank()) append("前:$prefix ")
            if (suffix.isNotBlank()) append("后:$suffix ")
            if (findText.isNotBlank()) append("查:$findText→$replaceText ")
            if (useRegex) append("正则 ")
            if (useNumbering) append("#$numberStart+$numberStep(${numberDigits}位${numberPosition.label})")
            if (isBlank) append("（空规则）")
        }

    val isBlank: Boolean
        get() = prefix.isBlank() && suffix.isBlank() && findText.isBlank() && !useRegex && !useNumbering
}

object RenamePresetHolder {
    val items = MutableStateFlow<List<RenamePreset>>(emptyList())
}
