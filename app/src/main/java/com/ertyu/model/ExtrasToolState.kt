package com.ertyu.model

import com.ertyu.engine.ChecksumManifest
import com.ertyu.engine.DeepDiff
import com.ertyu.engine.ExtStat
import kotlinx.coroutines.flow.MutableStateFlow

object ExtrasToolsHolder { val tool = MutableStateFlow("") }

data class ManifestVerifyState(
    val visible: Boolean = false,
    val text: String = "",
    val entries: List<com.ertyu.engine.ChecksumManifest.ManifestEntry> = emptyList(),
    val results: List<Pair<com.ertyu.engine.ChecksumManifest.ManifestEntry, String>> = emptyList(),
    val busy: Boolean = false,
    val message: String = ""
)

data class DeepCompareState(
    val visible: Boolean = false,
    val diffs: List<DeepDiff> = emptyList(),
    val busy: Boolean = false,
    val progress: String = ""
)

data class ExtStatsState(
    val visible: Boolean = false,
    val title: String = "",
    val stats: List<ExtStat> = emptyList(),
    val busy: Boolean = false,
    val totalCount: Int = 0,
    val totalSize: Long = 0L
)

object ManifestVerifyHolder { val state = MutableStateFlow(ManifestVerifyState()) }
object DeepCompareHolder { val state = MutableStateFlow(DeepCompareState()) }
object ExtStatsHolder { val state = MutableStateFlow(ExtStatsState()) }
