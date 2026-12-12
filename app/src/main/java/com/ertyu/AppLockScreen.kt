@file:Suppress("DEPRECATION")
package com.ertyu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.Lock
import kotlinx.coroutines.flow.update
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ertyu.engine.AppLockEngine
import com.ertyu.model.AppLockHolder

@Composable
fun AppLockScreen(vm: MainViewModel) {
    val state by AppLockHolder.state.collectAsState()
    if (!state.locked) return
    val context = androidx.compose.ui.platform.LocalContext.current
    var pin by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(androidx.compose.material.icons.Icons.Default.Lock,
                contentDescription = null, modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text("请输入应用锁 PIN", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 8) pin = it.filter { c -> c.isDigit() } },
                label = { Text("PIN（4-8 位）") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = state.error != null,
                supportingText = { state.error?.let { Text(it) } }
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (AppLockEngine.verify(context, pin)) {
                        AppLockHolder.state.value = com.ertyu.model.AppLockState(locked = false)
                        pin = ""
                    } else {
                        AppLockHolder.state.update { it.copy(error = "PIN 错误") }
                    }
                },
                enabled = pin.length >= 4
            ) { Text("解锁") }
        }
    }
}
