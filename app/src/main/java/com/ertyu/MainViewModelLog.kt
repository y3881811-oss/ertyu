package com.ertyu

import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.model.LogEntry
import com.ertyu.model.LogState
import com.ertyu.model.LogStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun MainViewModel.openLogViewer() {
    LogStateHolder.state.value = LogStateHolder.state.value.copy(visible = true)
    refreshLogs()
}

fun MainViewModel.closeLogViewer() {
    LogStateHolder.state.value = LogState(visible = false)
}

fun MainViewModel.updateLogSearch(query: String) {
    LogStateHolder.state.update { it.copy(searchQuery = query) }
}

fun MainViewModel.setLogFilter(level: String?) {
    LogStateHolder.state.update { it.copy(filterLevel = level) }
}

fun MainViewModel.updateLogDirectory(newPath: String?) {
    AppLogger.setCustomPath(getApplication(), newPath)
    showToast("日志目录已更新: ${AppLogger.getLogDir().absolutePath}")
    refreshLogs()
}

fun MainViewModel.refreshLogs() {
    if (LogStateHolder.state.value.isLoading) return
    LogStateHolder.state.update { it.copy(isLoading = true) }

    viewModelScope.launch(Dispatchers.IO) {
        // 1. 读取结构化应用日志
        val logDir = AppLogger.getLogDir()
        val allEntries = mutableListOf<LogEntry>()
        if (logDir.exists() && logDir.isDirectory) {
            // allLogs 按文件修改时间倒序（新文件先），每个文件内也倒序（新日志在前）
            com.ertyu.engine.LogRotation.allLogs(logDir).take(7).forEach { file ->
                val inFile = mutableListOf<LogEntry>()
                try {
                    file.forEachLine { line ->
                        val regex = Regex("^(\\d{2}:\\d{2}:\\d{2}\\.\\d{3}) \\[(\\w)\\] \\[(.*?)\\] (.*)$")
                        val match = regex.find(line)
                        if (match != null) {
                            inFile.add(LogEntry(match.groupValues[1], match.groupValues[2], match.groupValues[3], match.groupValues[4]))
                        } else if (line.isNotBlank() && inFile.isNotEmpty()) {
                            val last = inFile.removeAt(inFile.size - 1)
                            inFile.add(last.copy(message = last.message + "\n" + line))
                        }
                    }
                } catch (_: Exception) { }
                allEntries.addAll(inFile.reversed())
            }
        }


        // 2. 抓取底层系统 Logcat
        val logcatLines = mutableListOf<String>()
        try {
            // 源头就按本应用 tag 过滤，避免被 BackgroundFallback 等系统日志刷出缓冲区
            val process = Runtime.getRuntime().exec(
                arrayOf("/system/bin/logcat", "-d", "-v", "threadtime", "EYU_Log:*", "com.ertyu:*")
            )
            val reader = process.inputStream.bufferedReader()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                line?.let { logcatLines.add(it) }
                if (logcatLines.size > 800) logcatLines.removeAt(0)
            }
            reader.close()
        } catch (_: Exception) { }
        // 过滤系统噪声，只留本应用相关日志（与采集器规则一致）
        val filtered = com.ertyu.engine.LogFilterUtil.filterForDisplay(logcatLines)

        withContext(Dispatchers.Main) {
            LogStateHolder.state.update { 
                it.copy(
                    logs = allEntries,
                    logcatLines = filtered,
                    isLoading = false,
                    stats = com.ertyu.model.LogStats(
                        errors = allEntries.count { it.level == "E" },
                        warnings = allEntries.count { it.level == "W" },
                        infos = allEntries.count { it.level == "I" },
                        debugs = allEntries.count { it.level == "D" },
                        totalBytes = com.ertyu.engine.LogRotation.allLogs(logDir).sumOf { it.length() }
                    )
                ) 
            }
        }
    }
}

fun MainViewModel.clearLogs() {
    viewModelScope.launch(Dispatchers.IO) {
        com.ertyu.engine.LogTailReader.reset()
        AppLogger.getLogDir().listFiles()?.forEach { it.delete() }
        withContext(Dispatchers.Main) {
            LogStateHolder.state.update { it.copy(logs = emptyList(), logcatLines = emptyList()) }
        }
    }
}

fun MainViewModel.exportLogs(errorsOnly: Boolean = false) {
    viewModelScope.launch(Dispatchers.IO) {
        LogStateHolder.state.update { it.copy(isExporting = true) }
        try {
            val logDir = AppLogger.getLogDir()
            val state = LogStateHolder.state.value
            
            if ((!logDir.exists() || logDir.listFiles().isNullOrEmpty()) && state.logcatLines.isEmpty()) {
                withContext(Dispatchers.Main) {
                    showToast("没有日志可导出")
                    LogStateHolder.state.update { it.copy(isExporting = false) }
                }
                return@launch
            }

            val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())
            val zipFile = File(android.os.Environment.getExternalStorageDirectory(), "EYU_Logs_$dateStr.zip")
            
            val redact = state.exportRedact
            fun sanitize(text: String): String {
                if (!redact) return text
                return text
                    .replace(Regex("(/storage/emulated/0/)[^\\s，。]+"), "$1***")
                    .replace(Regex("(?i)(ghp_[A-Za-z0-9]{20,})"), "***TOKEN***")
                    .replace(Regex("(?i)(password|passwd|pwd|token|secret)[=:\\s]+[^\\s,;]+"), "$1=***")
            }
            ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
                // 打包 .log 文件（含轮转副本）；errorsOnly 时只保留 E/F 行 + 堆栈续行
                com.ertyu.engine.LogRotation.allLogs(logDir).forEach { file ->
                    val content = if (errorsOnly) {
                        com.ertyu.engine.LogRotation.readLines(file).filter { line ->
                            line.contains(" [E] ") || line.contains(" [F] ") ||
                                line.trimStart().startsWith("at ") ||
                                line.trimStart().startsWith("Caused by:") ||
                                line.trimStart().startsWith("Suppressed:")
                        }.joinToString("\n")
                    } else com.ertyu.engine.LogRotation.readText(file)
                    if (content.isNotBlank()) {
                        zos.putNextEntry(ZipEntry("AppLogs/${file.name}"))
                        zos.write(sanitize(content).toByteArray())
                        zos.closeEntry()
                    }
                }
                // 将内存中的 Logcat 打包（按当前过滤）
                zos.putNextEntry(ZipEntry("SystemLogcat.txt"))
                zos.write(sanitize(state.filteredLogcatLines.joinToString("\n")).toByteArray())
                zos.closeEntry()
            }
            
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    getApplication(),
                    "${getApplication<android.app.Application>().packageName}.fileprovider",
                    zipFile
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                getApplication<android.app.Application>().startActivity(
                    Intent.createChooser(intent, "分享日志").apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
                LogStateHolder.state.update { it.copy(isExporting = false) }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                showToast("导出失败: ${e.message}")
                LogStateHolder.state.update { it.copy(isExporting = false) }
            }
        }
    }
}

/** 重启 logcat 监听（采集器卡住/被系统杀掉时用） */
fun MainViewModel.restartLogCollector() {
    com.ertyu.engine.LogcatCollector.stop()
    com.ertyu.engine.LogcatCollector.start()
    showToast("日志监听已重启")
    refreshLogs()
}

fun MainViewModel.setModuleFilter(module: String?) {
    LogStateHolder.state.update { it.copy(moduleFilter = module) }
}

fun MainViewModel.availableLogModules(): List<String> =
    LogStateHolder.state.value.logs.map { it.module }.distinct().sorted()
