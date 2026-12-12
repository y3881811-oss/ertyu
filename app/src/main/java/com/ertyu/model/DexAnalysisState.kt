package com.ertyu.model

import com.ertyu.engine.ClassDetail
import com.ertyu.engine.DexStats
import com.ertyu.engine.StringHit
import com.ertyu.engine.XrefHit
import kotlinx.coroutines.flow.MutableStateFlow

data class DexAnalysisState(
    val tool: String = "",          // stats / class / strings / xref / hierarchy
    val dexFiles: List<String> = emptyList(),
    val dexName: String = "",
    val stats: DexStats? = null,
    val detail: ClassDetail? = null,
    val stringHits: List<StringHit> = emptyList(),
    val xrefHits: List<XrefHit> = emptyList(),
    val hierarchy: Triple<List<String>, List<String>, List<String>>? = null,
    val query: String = "",
    val busy: Boolean = false,
    val error: String? = null
)

object DexAnalysisHolder {
    val state = MutableStateFlow(DexAnalysisState())
}
