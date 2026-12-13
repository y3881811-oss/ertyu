package com.ertyu.engine

/**
 * 压缩包“需要密码/密码错误”异常识别：沿 cause 链找密码相关字样。
 * 独立新文件，供 ArchiveBrowser 列表/提取判断。
 */
object ArchivePasswordHint {
    fun isPasswordError(t: Throwable): Boolean {
        var e: Throwable? = t
        while (e != null) {
            val m = e.message.orEmpty()
            if (m.equals("PASSWORD_REQUIRED", ignoreCase = true)) return true
            if (m.contains("password", ignoreCase = true) ||
                m.contains("encrypted", ignoreCase = true) ||
                m.contains("wrong password", ignoreCase = true)
            ) return true
            e = e.cause
        }
        return false
    }
}
