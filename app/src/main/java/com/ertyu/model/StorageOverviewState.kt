package com.ertyu.model

import com.ertyu.engine.StorageOverviewEngine.VolumeUsage
import kotlinx.coroutines.flow.MutableStateFlow

data class StorageOverviewState(
    val visible: Boolean = false,
    val volumes: List<VolumeUsage> = emptyList(),
    val byType: List<Pair<String, Long>> = emptyList(),
    val busy: Boolean = false
)

object StorageOverviewHolder {
    val state = MutableStateFlow(StorageOverviewState())
}
