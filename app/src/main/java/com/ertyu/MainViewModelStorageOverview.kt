package com.ertyu

import android.os.Environment
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.StorageOverviewEngine
import com.ertyu.model.StorageOverviewHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openStorageOverview() {
    StorageOverviewHolder.state.value = com.ertyu.model.StorageOverviewState(visible = true, busy = true)
    viewModelScope.launch {
        val volumes = StorageOverviewEngine.volumes()
        StorageOverviewHolder.state.update { it.copy(volumes = volumes) }
        val types = StorageOverviewEngine.byType(Environment.getExternalStorageDirectory())
        StorageOverviewHolder.state.update { it.copy(byType = types, busy = false) }
    }
}

fun MainViewModel.closeStorageOverview() {
    StorageOverviewHolder.state.value = com.ertyu.model.StorageOverviewState()
}
