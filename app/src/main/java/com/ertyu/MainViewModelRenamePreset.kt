package com.ertyu

import com.ertyu.engine.RenamePresetStore
import com.ertyu.model.RenamePreset
import kotlinx.coroutines.flow.MutableStateFlow

/** 保存规则预设的命名弹窗状态 */
data class RenamePresetPromptState(val visible: Boolean = false, val editingName: String = "")
object RenamePresetPromptHolder {
    val state = MutableStateFlow(RenamePresetPromptState())
}

/** 把一条预设套用到当前批量重命名规则（预览由 updateBatchRename 自动重算） */
fun MainViewModel.applyRenamePreset(p: RenamePreset) {
    updateBatchRename {
        it.copy(
            prefix = p.prefix, suffix = p.suffix,
            findText = p.findText, replaceText = p.replaceText,
            useRegex = p.useRegex, useNumbering = p.useNumbering,
            numberStart = p.numberStart, numberStep = p.numberStep,
            numberDigits = p.numberDigits, numberPosition = p.numberPosition
        )
    }
    _toast.value = "已套用预设：${p.name}"
}

fun MainViewModel.requestSaveRenamePreset() {
    RenamePresetPromptHolder.state.value = RenamePresetPromptState(visible = true, editingName = "")
}

fun MainViewModel.updateRenamePresetName(name: String) {
    RenamePresetPromptHolder.state.value = RenamePresetPromptHolder.state.value.copy(editingName = name)
}

fun MainViewModel.dismissRenamePreset() {
    RenamePresetPromptHolder.state.value = RenamePresetPromptState()
}

/** 把当前批量重命名规则存为预设 */
fun MainViewModel.confirmSaveRenamePreset() {
    val name = RenamePresetPromptHolder.state.value.editingName.trim()
    if (name.isEmpty()) {
        _toast.value = "请输入预设名称"
        return
    }
    val s = BatchToolsState.batchRenameState.value
    RenamePresetStore.add(
        getApplication(),
        RenamePreset(
            name = name,
            prefix = s.prefix, suffix = s.suffix,
            findText = s.findText, replaceText = s.replaceText,
            useRegex = s.useRegex, useNumbering = s.useNumbering,
            numberStart = s.numberStart, numberStep = s.numberStep,
            numberDigits = s.numberDigits, numberPosition = s.numberPosition
        )
    )
    RenamePresetPromptHolder.state.value = RenamePresetPromptState()
    _toast.value = "已保存规则预设：$name"
}

fun MainViewModel.deleteRenamePreset(name: String) {
    RenamePresetStore.remove(getApplication(), name)
    _toast.value = "已删除预设：$name"
}
