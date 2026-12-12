package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.LogRotation
import com.ertyu.model.LogStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private var autoRefreshJob: Job? = null

fun MainViewModel.toggleAutoRefresh(on: Boolean) {
    LogStateHolder.state.update { it.copy(autoRefresh = on) }
    autoRefreshJob?.cancel()
    autoRefreshJob = null
    if (on) {
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(4000)
                refreshLogsQuiet()
            }
        }
    }
}

/** 静默刷新：保留选择状态，不显示 loading */
private fun MainViewModel.refreshLogsQuiet() {
    viewModelScope.launch(Dispatchers.IO) {
        val entries = readStructuredLogs()
        val stats = computeStats(entries)
        withContext(Dispatchers.Main) {
            LogStateHolder.state.update { it.copy(logs = entries, stats = stats) }
        }
    }
}

private fun readStructuredLogs(selectedDate: String? = null): List<com.ertyu.model.LogEntry> {
    val dir = AppLogger.getLogDir()
    val files = if (selectedDate != null) LogRotation.filesForDate(dir, selectedDate)
                else LogRotation.allLogs(dir).take(7)
    val all = mutableListOf<com.ertyu.model.LogEntry>()
    files.forEach { file ->
        try {
            file.forEachLine { line ->
                val regex = Regex("^(\\d{2}:\\d{2}:\\d{2}\\.\\d{3}) \\[(\\w)\\] \\[(.*?)\\] (.*)$")
                val m = regex.find(line)
                if (m != null) {
                    all.add(com.ertyu.model.LogEntry(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4]))
                } else if (line.isNotBlank() && all.isNotEmpty()) {
                    val last = all.removeAt(all.size - 1)
                    all.add(last.copy(message = last.message + "\n" + line))
                }
            }
        } catch (_: Exception) { }
    }
    return all.reversed()
}

private fun computeStats(entries: List<com.ertyu.model.LogEntry>): com.ertyu.model.LogStats {
    return com.ertyu.model.LogStats(
        errors = entries.count { it.level == "E" },
        warnings = entries.count { it.level == "W" },
        infos = entries.count { it.level == "I" },
        debugs = entries.count { it.level == "D" },
        totalBytes = LogRotation.allLogs(AppLogger.getLogDir()).sumOf { it.length() }
    )
}

fun MainViewModel.setLogDate(date: String?) {
    LogStateHolder.state.update { it.copy(selectedDate = date) }
    viewModelScope.launch(Dispatchers.IO) {
        val entries = readStructuredLogs(date)
        val stats = computeStats(entries)
        withContext(Dispatchers.Main) {
            LogStateHolder.state.update { it.copy(logs = entries, stats = stats) }
        }
    }
}

fun MainViewModel.setVerboseLogging(on: Boolean) {
    AppLogger.isVerboseLoggingEnabled = on
    LogStateHolder.state.update { it.copy(verboseEnabled = on) }
    showToast(if (on) "详细日志（D级）已开启" else "详细日志（D级）已关闭")
}

fun MainViewModel.setExportRedact(on: Boolean) {
    LogStateHolder.state.update { it.copy(exportRedact = on) }
}

fun MainViewModel.availableLogDates(): List<String> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    return LogRotation.allLogs(AppLogger.getLogDir())
        .mapNotNull { f ->
            val name = f.name.removeSuffix(".log").substringAfter("app_")
            val base = name.substringBeforeLast('.')
            base.takeIf { it.length == 10 && it[4] == '-' && it[7] == '-' }
        }
        .distinct().sortedDescending()
}
