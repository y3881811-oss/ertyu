package com.ertyu.engine

import com.android.tools.smali.smali.Smali
import com.android.tools.smali.smali.SmaliOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 把 smali 文本汇编回 classes.dex */
object SmaliAssembler {

    /** 汇编多个 smali 文件为一个 dex */
    suspend fun assemble(files: List<String>, outputDex: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (files.isEmpty()) throw IllegalArgumentException("没有 smali 文件")
            val options = SmaliOptions().apply {
                outputDexFile = outputDex.absolutePath
                apiLevel = 26
                jobs = 4
                verboseErrors = true
            }
            try {
                val ok = Smali.assemble(options, files)
                if (!ok || !outputDex.isFile) {
                    throw IllegalStateException("汇编失败：smali 语法可能有误")
                }
                outputDex
            } finally {
            }
        }
    }

    suspend fun assemble(smaliText: String, outputDex: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (smaliText.isBlank()) throw IllegalArgumentException("smali 内容为空")
            val tmpDir = File(outputDex.parentFile, ".smali_build_${System.currentTimeMillis()}")
            val smaliFile = File(tmpDir, "Edited.smali")
            tmpDir.mkdirs()
            smaliFile.writeText(smaliText)

            val options = SmaliOptions().apply {
                outputDexFile = outputDex.absolutePath
                apiLevel = 26
                jobs = 4
                verboseErrors = true
            }
            try {
                val ok = Smali.assemble(options, listOf(smaliFile.absolutePath))
                if (!ok || !outputDex.isFile) {
                    throw IllegalStateException("汇编失败：smali 语法可能有误")
                }
                outputDex
            } finally {
                tmpDir.deleteRecursively()
            }
        }
    }
}
