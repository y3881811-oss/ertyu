package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

data class TestResult(val ok: Boolean, val entries: Int, val message: String)

/** 压缩包完整性测试：不解压，只校验 CRC / 结构 */
object ArchiveTester {

    suspend fun test(file: File): TestResult = withContext(Dispatchers.IO) {
        try {
            when {
                file.name.endsWith(".zip", true) -> testZip(file)
                file.name.endsWith(".7z", true) && SevenZipCli.isAvailable() -> test7z(file)
                else -> TestResult(
                    true, 0,
                    "该格式没有本地校验器，可用压缩工具的「测试」功能检查"
                )
            }
        } catch (e: Exception) {
            TestResult(false, 0, e.message ?: "校验出错")
        }
    }

    private fun testZip(file: File): TestResult {
        ZipFile(file).use { zip ->
            val entries = zip.entries().toList()
            if (entries.isEmpty()) return TestResult(false, 0, "压缩包里没有条目")
            val buf = ByteArray(64 * 1024)
            entries.forEach { e ->
                if (e.isDirectory) return@forEach
                zip.getInputStream(e).use { input ->
                    while (input.read(buf) >= 0) { /* 读一遍触发 CRC 校验 */ }
                }
            }
            return TestResult(true, entries.size, "CRC 校验通过，共 ${entries.size} 个条目")
        }
    }

    private suspend fun test7z(file: File): TestResult {
        val bin = SevenZipCli.binFile()
            ?: return TestResult(false, 0, "7zz 组件不可用")
        val cmd = listOf(bin.absolutePath, "t", file.absolutePath)
        val result = StringBuilder()
        val exit = try {
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            result.append(proc.inputStream.bufferedReader().readText())
            proc.waitFor()
        } catch (e: Exception) {
            return TestResult(false, 0, "7zz 无法启动：${e.message}")
        }
        val lines = result.lines().filter { it.contains("Everything is Ok") || it.contains("ERROR") }
        return if (exit == 0) {
            TestResult(true, 0, lines.lastOrNull() ?: "7z 校验通过")
        } else {
            TestResult(false, 0, lines.lastOrNull() ?: "7z 校验失败（code=$exit）")
        }
    }
}
