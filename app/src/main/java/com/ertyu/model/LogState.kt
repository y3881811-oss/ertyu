package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class LogState(
    val visible: Boolean = false,
    val logs: List<LogEntry> = emptyList(),
    val logcatLines: List<String> = emptyList(), // 👈 将 Logcat 按行拆分，方便 LazyColumn 渲染
    val searchQuery: String = "",
    val filterLevel: String? = null,
    val moduleFilter: String? = null,
    val isExporting: Boolean = false,
    val isLoading: Boolean = false,
    val autoRefresh: Boolean = false,
    val selectedDate: String? = null,
    val verboseEnabled: Boolean = true,
    val exportRedact: Boolean = false,
    val stats: LogStats = LogStats()
) {
    /** logcat 也按级别+搜索过滤（E/W/I 从行里识别） */
    val filteredLogcatLines: List<String>
        get() {
            val q = searchQuery.lowercase()
            return logcatLines.filter { line ->
                val levelOk = filterLevel == null || when (filterLevel) {
                    "E" -> line.contains(" E/") || line.contains("[E]")
                    "W" -> line.contains(" W/") || line.contains("[W]")
                    "I" -> line.contains(" I/") || line.contains("[I]")
                    else -> true
                }
                val qOk = q.isEmpty() || line.lowercase().contains(q)
                levelOk && qOk
            }
        }

    val filteredLogs: List<LogEntry>
        get() = logs.filter {
            (filterLevel == null || it.level == filterLevel) &&
            (moduleFilter == null || it.module == moduleFilter) &&
            (searchQuery.isEmpty() || it.message.contains(searchQuery, ignoreCase = true) || it.module.contains(searchQuery, ignoreCase = true))
        }
}

data class LogStats(
    val errors: Int = 0,
    val warnings: Int = 0,
    val infos: Int = 0,
    val debugs: Int = 0,
    val totalBytes: Long = 0L
)

data class LogEntry(val time: String, val level: String, val module: String, val message: String)

object LogStateHolder {
    val state = MutableStateFlow(LogState())
}