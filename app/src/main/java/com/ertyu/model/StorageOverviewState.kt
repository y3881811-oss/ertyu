package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

data class VolumeUsage(
    val name: String,
    val path: String,
    val total: Long,
    val used: Long,
    val free: Long
)

data class StorageOverviewState(
    val visible: Boolean = false,
    val volumes: List<VolumeUsage> = emptyList(),
    val byType: List<Pair<String, Long>> = emptyList(),
    val busy: Boolean = false
)

object StorageOverviewHolder {
    val state = MutableStateFlow(StorageOverviewState())
}
