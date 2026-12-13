package com.ertyu.model

import com.ertyu.engine.LinkInfo
import com.ertyu.engine.ManifestDiff
import com.ertyu.engine.SpeedResult
import kotlinx.coroutines.flow.MutableStateFlow

data class BenchmarkState(
    val visible: Boolean = false, val running: Boolean = false,
    val result: SpeedResult? = null, val error: String? = null
)

data class LinkInfoState(
    val visible: Boolean = false, val info: LinkInfo? = null, val error: String? = null
)

data class ManifestDiffState(
    val visible: Boolean = false, val busy: Boolean = false,
    val textA: String = "", val textB: String = "",
    val diff: ManifestDiff? = null, val message: String = ""
)

object BenchmarkHolder { val state = MutableStateFlow(BenchmarkState()) }
object LinkInfoHolder { val state = MutableStateFlow(LinkInfoState()) }
object ManifestDiffHolder { val state = MutableStateFlow(ManifestDiffState()) }
