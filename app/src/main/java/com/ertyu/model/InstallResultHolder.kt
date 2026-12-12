package com.ertyu.model

import kotlinx.coroutines.flow.MutableSharedFlow

/** 系统 PackageInstaller 返回结果（成功/失败/用户取消等） */
data class InstallResultEvent(val status: Int, val message: String?)

object InstallResultHolder {
    val events = MutableSharedFlow<InstallResultEvent>(extraBufferCapacity = 8)
}
