@file:Suppress("UNUSED_RETURN_VALUE","DEPRECATION")
package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
// 核心修改：将 org.jf 替换为 com.android.tools.smali
import com.android.tools.smali.baksmali.Baksmali
import com.android.tools.smali.baksmali.BaksmaliOptions
import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.iface.DexFile
import java.io.File

object DexDecompiler {

    suspend fun listClasses(
        apkFile: File,
        dexName: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val dex = loadDex(apkFile, dexName)
            dex.classes.map { it.type }.sorted()
        } catch (_: Throwable) {}
    }

    suspend fun decompileClass(
        apkFile: File,
        dexName: String,
        classType: String,
        cacheDir: File
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cacheTag = apkFile.nameWithoutExtension + "_" +
                    apkFile.length() + "_" +
                    dexName.replace('.', '_')
            val outDir = File(cacheDir, "smali/$cacheTag")
            if (!outDir.exists()) outDir.mkdirs()

            val smaliRelPath = classType
                .removePrefix("L")
                .removeSuffix(";")
                .replace('$', '_') + ".smali"
            val smaliFile = File(outDir, smaliRelPath)

            if (!smaliFile.exists()) {
                val dex = loadDex(apkFile, dexName)
                val options = BaksmaliOptions()
                // API 完全兼容
                Baksmali.disassembleDexFile(dex, outDir, 4, options)
            }

            if (smaliFile.exists()) {
                smaliFile.readText()
            } else {
                throw IllegalStateException("未找到类：$classType")
            }
        } catch (_: Throwable) {}
    }

    private fun loadDex(apkFile: File, dexName: String): DexFile {
        val entry = DexFileFactory.loadDexEntry(
            apkFile,
            dexName,
            true,
            Opcodes.getDefault()
        )
        return entry.dexFile
    }

    /** 反编译整个 dex 到目标目录，返回生成的 .smali 文件数 */
    suspend fun decompileAll(
        apkFile: File,
        dexName: String,
        outDir: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (!outDir.exists() && !outDir.mkdirs()) {
                throw IllegalStateException("无法创建输出目录")
            }
            val dex = loadDex(apkFile, dexName)
            val options = BaksmaliOptions()
            Baksmali.disassembleDexFile(dex, outDir, 4, options)
            val count = outDir.walkTopDown().count { it.isFile && it.extension == "smali" }
            if (count == 0) throw IllegalStateException("没有生成 smali 文件")
            count
        } catch (_: Throwable) {}
    }

    fun clearCache(cacheDir: File) {
        try { File(cacheDir, "smali").deleteRecursively() } catch (_: Throwable) {}
    }
}