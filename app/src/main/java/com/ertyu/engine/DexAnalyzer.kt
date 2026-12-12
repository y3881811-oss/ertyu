@file:Suppress("REDUNDANT_CALL_OF_CONVERSION_METHOD","UNUSED_RETURN_VALUE")
package com.ertyu.engine

import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.DexFile
import com.android.tools.smali.dexlib2.iface.Method
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

data class DexStats(
    val classes: Int, val methods: Int, val fields: Int, val strings: Int, val dexName: String,
    val fileSize: Long
)

data class ClassDetail(
    val type: String,
    val superClass: String?,
    val interfaces: List<String>,
    val accessFlags: Int,
    val fields: List<String>,
    val methods: List<String>
) {
    val isPublic get() = accessFlags and 0x1 != 0
    val isInterface get() = accessFlags and 0x200 != 0
    val isEnum get() = accessFlags and 0x4000 != 0
}

data class StringHit(val value: String, val owners: List<String>)

data class XrefHit(val className: String, val methodSignature: String)

object DexAnalyzer {

    private fun load(apk: File, dexName: String): DexFile =
        DexFileFactory.loadDexEntry(apk, dexName, true, Opcodes.getDefault()).dexFile

    /** 多 dex 列表（APK 里所有 classes*.dex） */
    fun listDexFiles(apk: File): List<String> = try {
        DexFileFactory.loadDexContainer(apk, Opcodes.getDefault()).dexEntryNames
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun stats(apk: File, dexName: String): Result<DexStats> = withContext(Dispatchers.IO) {
        runCatching {
            val dex = load(apk, dexName)
            var methods = 0
            var fields = 0
            var strings = 0
            val classes = dex.classes
            classes.forEach { c ->
                methods += c.methods.count()
                fields += c.fields.count()
            }
            // 字符串常量：从所有方法的 const-string 指令里收集（去重）
            val strs = HashSet<String>()
            classes.forEach { c ->
                c.methods.forEach { m ->
                    try {
                        m.implementation?.instructions?.forEach { ins ->
                            if (ins is ReferenceInstruction && ins.reference is StringReference) {
                                strs.add((ins.reference as StringReference).string)
                            }
                        }
                    } catch (_: Exception) { }
                }
            }
            strings = strs.size
            val size = try { apk.length() } catch (_: Exception) { 0L }
            DexStats(classes.size, methods, fields, strings, dexName, size)
        }
    }

    suspend fun classDetail(apk: File, dexName: String, type: String): Result<ClassDetail> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dex = load(apk, dexName)
                val c: ClassDef = dex.classes.firstOrNull { it.type == type }
                    ?: throw IllegalStateException("找不到类：$type")
                ClassDetail(
                    type = c.type,
                    superClass = c.superclass,
                    interfaces = c.interfaces.toList(),
                    accessFlags = c.accessFlags,
                    fields = c.fields.map { f ->
                        "${flags(f.accessFlags)} ${f.type} ${f.name}"
                    }.sorted(),
                    methods = c.methods.map { m ->
                        "${flags(m.accessFlags)} ${m.returnType} ${m.name}(${m.parameterTypes.joinToString(",")})"
                    }.sorted()
                )
            }
        }

    /** 按字符串常量搜索，返回字符串与引用它的类 */
    suspend fun searchStrings(
        apk: File, dexName: String, query: String, maxHits: Int = 100
    ): Result<List<StringHit>> = withContext(Dispatchers.IO) {
        runCatching {
            if (query.isBlank()) return@withContext Result.success(emptyList<StringHit>())
            val dex = load(apk, dexName)
            val q = query.lowercase()
            val out = ArrayList<StringHit>()
            val symbols = HashSet<String>()
            dex.classes.forEach { c ->
                c.methods.forEach { m ->
                    try {
                        m.implementation?.instructions?.forEach { ins ->
                            if (ins is ReferenceInstruction && ins.reference is StringReference) {
                                symbols.add((ins.reference as StringReference).string)
                            }
                        }
                    } catch (_: Exception) { }
                }
            }
            for (s in symbols) {
                currentCoroutineContext().ensureActive()
                val str = s.toString()
                if (!str.lowercase().contains(q)) continue
                val owners = HashSet<String>()
                for (c in dex.classes) {
                    try {
                        if (c.methods.any { m ->
                            try {
                                m.implementation?.instructions?.any { ins ->
                                    ins.toString().contains(str, ignoreCase = true)
                                } == true
                            } catch (_: Exception) { false }
                        }) owners.add(c.type)
                    } catch (_: Exception) { }
                    if (owners.size >= 20) break
                }
                out.add(StringHit(str, owners.toList()))
                if (out.size >= maxHits) break
            }
            out
        }
    }

    /** 方法交叉引用：找调用了方法名的类 */
    suspend fun xrefMethod(
        apk: File, dexName: String, methodName: String, maxHits: Int = 100
    ): Result<List<XrefHit>> = withContext(Dispatchers.IO) {
        runCatching {
            if (methodName.isBlank()) return@withContext Result.success(emptyList<XrefHit>())
            val dex = load(apk, dexName)
            val out = ArrayList<XrefHit>()
            val nameLower = methodName.lowercase()
            outer@ for (c in dex.classes) {
                currentCoroutineContext().ensureActive()
                for (m: Method in c.methods) {
                    try {
                        if (m.implementation?.instructions?.any { ins ->
                            ins.toString().lowercase().contains(nameLower)
                        } == true) {
                            out.add(
                                XrefHit(
                                    c.type,
                                    "${m.returnType} ${m.name}(${m.parameterTypes.joinToString(",")})"
                                )
                            )
                            if (out.size >= maxHits) break@outer
                        }
                    } catch (_: Exception) { }
                }
            }
            out
        }
    }

    /** 继承关系：某类的父类/接口 + 它的直接子类 */
    suspend fun hierarchy(
        apk: File, dexName: String, type: String
    ): Result<Triple<List<String>, List<String>, List<String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val dex = load(apk, dexName)
            val classes = dex.classes.toList()
            val me = classes.firstOrNull { it.type == type }
                ?: throw IllegalStateException("找不到类：$type")
            val parents = ArrayList<String>()
            me.superclass?.let { parents.add(it) }
            parents.addAll(me.interfaces)
            val children = classes.filter { it.superclass == type || type in it.interfaces }.map { it.type }
            val siblings = classes.filter { me.superclass != null && it.superclass == me.superclass && it.type != type }
                .map { it.type }.take(50)
            Triple(parents, children.take(100), siblings)
        }
    }

    private fun flags(f: Int): String = buildString {
        if (f and 0x1 != 0) append("public ")
        if (f and 0x2 != 0) append("private ")
        if (f and 0x4 != 0) append("protected ")
        if (f and 0x8 != 0) append("static ")
        if (f and 0x10 != 0) append("final ")
        if (f and 0x40 != 0) append("constructor ")
        if (f and 0x400 != 0) append("abstract ")
        if (f and 0x100 != 0) append("virtual ")
    }.trim()
}
