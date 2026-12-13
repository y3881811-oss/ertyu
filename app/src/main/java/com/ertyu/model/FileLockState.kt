package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 文件/文件夹锁对话框状态（独立新文件）。
 * mode: "verify"=打开时校验；"set"=设置密码；"remove"=解除密码。
 * pendingAction：校验/设置成功后要执行的动作（如真正打开该项）。
 */
data class FileLockState(
    val visible: Boolean = false,
    val mode: String = "verify",
    val paths: List<String> = emptyList(),
    val error: String? = null,
    val busy: Boolean = false
)

object FileLockHolder {
    val state = MutableStateFlow(FileLockState())
    /** 校验通过后执行（仅 verify 模式使用），用完置空 */
    var pendingAction: (() -> Unit)? = null
}
