package com.ertyu.engine

import android.content.Context

/**
 * 让 zstd-jni 使用 we 自编译的 Android(bionic) native so。
 * zstd-jni 默认的 loadLibrary("zstd-jni-1.6.0-3") + jar 资源探测在 Android 上会失败
 * （jar 里是 glibc so）。用官方逃生舱 ZstdNativePath 直接 System.load 绝对路径，
 * 绕过探测。必须在任何 zstd 压缩/解压前调用。
 */
object ZstdNativeInit {
    fun init(context: Context) {
        try {
            val dir = context.applicationInfo.nativeLibraryDir
            val so = java.io.File(dir, "libzstd-jni-1.6.0-3.so")
            if (so.isFile) {
                System.setProperty("ZstdNativePath", so.absolutePath)
            }
        } catch (_: Throwable) {
        }
    }
}
