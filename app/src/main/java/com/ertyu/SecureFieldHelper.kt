package com.ertyu

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect

/**
 * 密码框新 API 迁移辅助：
 * - TextFieldState 与外部 String 变量双向同步
 * - 可选的字符过滤（如只保留数字、限制长度）
 *
 * 用法：
 *   val state = rememberSecureField(pwd) { pwd = it }
 *   OutlinedSecureTextField(state = state, label = { Text("密码") })
 */
@Composable
fun rememberSecureField(
    initial: String,
    onValueChange: (String) -> Unit,
    filter: (String) -> String = { it }
): TextFieldState {
    val state = rememberTextFieldState(initial)
    LaunchedEffect(Unit) {
        snapshotFlow { state.text.toString() }.collect { raw ->
            val filtered = filter(raw)
            if (filtered != raw) {
                state.edit { replace(0, length, filtered) }
            }
            onValueChange(filtered)
        }
    }
    return state
}

/** 只保留数字并限制长度的输入过滤 */
fun digitsOnly(max: Int): InputTransformation = InputTransformation {
    val filtered = originalText.filter { it.isDigit() }.take(max)
    if (filtered != originalText.toString()) replace(0, originalText.length, filtered)
}

/**
 * 可编辑 TextFieldState 与外部变量双向同步：
 * - 用户输入 -> onChange 更新外部
 * - 外部值变化（且不是本次输入引起）-> 写回 state
 */
@Composable
fun rememberSyncedTextField(
    externalValue: String,
    onChange: (String) -> Unit
): TextFieldState {
    val state = rememberTextFieldState(externalValue)
    var lastEmitted by remember { mutableStateOf(externalValue) }
    LaunchedEffect(Unit) {
        snapshotFlow { state.text.toString() }.collect { raw ->
            if (raw != lastEmitted) {
                lastEmitted = raw
                onChange(raw)
            }
        }
    }
    LaunchedEffect(externalValue) {
        if (externalValue != lastEmitted) {
            lastEmitted = externalValue
            state.edit { replace(0, length, externalValue) }
        }
    }
    return state
}
