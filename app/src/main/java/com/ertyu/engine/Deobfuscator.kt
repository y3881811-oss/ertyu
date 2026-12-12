package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class MappingEntry(val from: String, val to: String, val kind: Kind) {
    enum class Kind { CLASS, METHOD, FIELD }
}

data class DeobfResult(
    val applied: Int,
    val smaliFiles: Int,
    val message: String
)

/**
 * 反 R8 混淆：
 * 1) 导入 mapping.txt（标准 R8 格式）解析出 类/方法/字段 映射
 * 2) 在反编译出的 smali 文本上做全局替换（类名 a.a -> com.foo.Bar）
 * 3) 用 SmaliAssembler 汇编回 dex
 *
 * 注意：没有 mapping 时无法还原原始名字，只能做启发式建议。
 */
object Deobfuscator {

    /** 解析 R8 mapping：
     *  com.example.User -> a.a:
     *      int id -> a
     *      void login() -> b
     */
    fun parseMapping(text: String): List<MappingEntry> {
        val out = ArrayList<MappingEntry>()
        var currentClass: Pair<String, String>? = null // original -> obfuscated (com.example.User -> a.a)
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isBlank() || line.startsWith("#")) return@forEach
            if (!line.startsWith(" ")) {
                // 类行： com.foo.Bar -> a.b:
                val body = line.removeSuffix(":")
                val parts = body.split(" -> ")
                if (parts.size == 2) {
                    val from = parts[0].trim()
                    val to = parts[1].trim()
                    currentClass = from to to
                    out.add(MappingEntry(to, from, MappingEntry.Kind.CLASS))
                }
            } else if (currentClass != null) {
                // 成员行： "    int id -> a" / "    void login() -> b"
                val body = line.trim()
                val parts = body.split(" -> ")
                if (parts.size == 2) {
                    val left = parts[0].trim()
                    val to = parts[1].trim()
                    // 方法带 ()，取名字
                    val fromName = when {
                        left.contains("(") -> left.substringBefore("(").substringAfterLast(" ").trim()
                        else -> left.substringAfterLast(" ").trim()
                    }
                    val kind = if (left.contains("(")) MappingEntry.Kind.METHOD else MappingEntry.Kind.FIELD
                    if (fromName.isNotBlank()) out.add(MappingEntry(to, fromName, kind))
                }
            }
        }
        return out
    }

    /** 在 smali 文本里应用映射。返回替换次数 */
    fun applyToSmali(smali: String, mappings: List<MappingEntry>): Pair<String, Int> {
        var text = smali
        var count = 0
        // 类名：L a/b/c; -> Lcom/example/User;
        mappings.filter { it.kind == MappingEntry.Kind.CLASS }.sortedByDescending { it.from.length }
            .forEach { m ->
                val from = "L" + m.from.replace('.', '/') + ";"
                val to = "L" + m.to.replace('.', '/') + ";"
                val c = countOccurrences(text, from)
                if (c > 0) {
                    text = text.replace(from, to)
                    count += c
                }
            }
        // 方法/字段名：只替换 "->name(" 与 "->name:" 形式，避免误伤字符串
        mappings.filter { it.kind != MappingEntry.Kind.CLASS }.sortedByDescending { it.from.length }
            .forEach { m ->
                val patterns = listOf("->${m.from}(" to "->${m.to}(", "->${m.from}:" to "->${m.to}:")
                patterns.forEach { (f, t) ->
                    val c = countOccurrences(text, f)
                    if (c > 0) {
                        text = text.replace(f, t)
                        count += c
                    }
                }
            }
        return text to count
    }

    /** 启发式：给混淆类起可读名字（基于父类/接口），只生成建议不自动应用 */
    fun heuristicNames(classes: List<com.ertyu.engine.ClassDetail>): List<Pair<String, String>> {
        return classes.mapNotNull { c ->
            val simple = c.type.removePrefix("L").removeSuffix(";").substringAfterLast('/')
            // 只处理 1~3 字符的短名（典型 R8 混淆）
            if (simple.length > 4) return@mapNotNull null
            val parent = c.superClass?.removePrefix("L")?.removeSuffix(";")?.substringAfterLast('/') ?: ""
            val suggestion = when {
                parent == "Activity" || parent.contains("Activity") -> "${simple}_Activity"
                parent == "Service" || parent.contains("Service") -> "${simple}_Service"
                c.isInterface -> "${simple}_Interface"
                c.isEnum -> "${simple}_Enum"
                else -> "Renamed_${simple}"
            }
            c.type to suggestion
        }
    }

    /** 垃圾类扫描：无父类关系、无字段、无方法的空壳类 */
    fun findJunkClasses(classes: List<com.ertyu.engine.ClassDetail>): List<String> =
        classes.filter { c ->
            c.fields.isEmpty() && c.methods.isEmpty() &&
                c.interfaces.isEmpty() &&
                (c.superClass == null || c.superClass == "Ljava/lang/Object;")
        }.map { it.type }

    private fun countOccurrences(text: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var n = 0
        var i = text.indexOf(needle)
        while (i >= 0) {
            n++
            i = text.indexOf(needle, i + needle.length)
        }
        return n
    }
}
