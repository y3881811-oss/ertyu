package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.Button

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.TtsHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TtsScreen(vm: MainViewModel) {
    val state by TtsHolder.state.collectAsState()
    if (!state.visible) return

    BackHandler { vm.closeTts() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("语音朗读") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeTts() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text("${state.content.length} 字", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                state.content.take(500) + if (state.content.length > 500) "…" else "",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.startTts(true) }, enabled = state.ready) { Text("从头朗读") }
                Button(onClick = { vm.startTts(false) }, enabled = state.ready && state.position > 0) {
                    Text("继续")
                }
                Button(onClick = { vm.pauseTts() }, enabled = state.speaking) { Text("停止") }
            }
        }
    }
}
