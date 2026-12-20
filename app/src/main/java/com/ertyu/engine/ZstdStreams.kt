package com.ertyu.engine

import io.airlift.compress.zstd.ZstdInputStream
import io.airlift.compress.zstd.ZstdOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * 纯 Java 的 zstd 输入/输出流（基于 aircompressor）。
 * Android 上 zstd-jni 自带的 linux/aarch64 so 依赖 glibc，加载必失败（UnsatisfiedLinkError），
 * 导致 tar.zst 压缩瞬间产生 0b 文件。这里用纯 Java 实现替换，无 native 依赖。
 */
object ZstdStreams {
    fun outputStream(dest: OutputStream): OutputStream = ZstdOutputStream(dest)
    fun inputStream(src: InputStream): InputStream = ZstdInputStream(src)
}
