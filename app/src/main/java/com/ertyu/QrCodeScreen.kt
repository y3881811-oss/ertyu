package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.OutlinedButton

import com.ertyu.Button

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.update

/** 二维码工具界面（独立新文件） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrCodeScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val state by com.ertyu.model.QrCodeHolder.state.collectAsState()
    var realtime by androidx.compose.runtime.remember { mutableStateOf(false) }
    var camDenied by androidx.compose.runtime.remember { mutableStateOf(false) }

    val requestCamera = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) realtime = true else camDenied = true
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) vm.decodeQrFromUri(context, uri)
    }

    BackHandler { vm.closeQrCode() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("二维码工具") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeQrCode() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 模式切换
            TabRow(selectedTabIndex = state.mode) {
                Tab(selected = state.mode == 0, onClick = {
                    com.ertyu.model.QrCodeHolder.state.update {
                        it.copy(mode = 0, message = null)
                    }
                }) { Text("生成二维码", modifier = Modifier.padding(12.dp)) }
                Tab(selected = state.mode == 1, onClick = {
                    com.ertyu.model.QrCodeHolder.state.update {
                        it.copy(mode = 1, message = null)
                    }
                }) { Text("扫描二维码", modifier = Modifier.padding(12.dp)) }
            }

            Spacer(Modifier.height(16.dp))

            if (state.mode == 0) {
                OutlinedTextField(
                    value = state.inputText,
                    onValueChange = { vm.updateQrInput(it) },
                    label = { Text("输入文本或链接") },
                    placeholder = { Text("https://github.com/y3881811-oss/ertyu") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { vm.generateQrCode() },
                        enabled = !state.busy && state.inputText.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (state.busy) "生成中…" else "生成") }
                    OutlinedButton(
                        onClick = { pickImage.launch("image/*") },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("从相册识别") }
                }

                state.bitmap?.let { bmp ->
                    Spacer(Modifier.height(20.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(4.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "生成的二维码",
                            modifier = Modifier
                                .padding(16.dp)
                                .size(260.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { vm.saveQrToGallery(context) },
                            modifier = Modifier.weight(1f)
                        ) { Text("保存图片") }
                        OutlinedButton(
                            onClick = { vm.copyQrText(context, state.inputText) },
                            modifier = Modifier.weight(1f)
                        ) { Text("复制内容") }
                    }
                }
            } else {
                if (realtime) {
                    Text(
                        "把二维码对准镜头，识别后会自动回填结果。",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        QrCameraPreview(
                            onDecoded = { text ->
                                realtime = false
                                vm.setQrScanResult(text)
                            },
                            onError = { err ->
                                realtime = false
                                vm.setQrMessage(err)
                            }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { realtime = false },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("关闭相机") }
                } else {
                    Text(
                        "实时扫码或从相册选择一张含二维码的图片。",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (camDenied) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "相机权限被拒绝，可改用相册识别。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { requestCamera.launch(android.Manifest.permission.CAMERA) },
                            modifier = Modifier.weight(1f)
                        ) { Text("实时扫码") }
                        OutlinedButton(
                            onClick = { pickImage.launch("image/*") },
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (state.busy) "识别中…" else "从相册识别") }
                    }
                }

                if (state.scanResult.isNotBlank()) {
                    Spacer(Modifier.height(20.dp))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("识别结果", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(state.scanResult, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    vm.copyQrText(context, state.scanResult)
                                }) { Text("复制") }
                                OutlinedButton(onClick = {
                                    vm.openQrLink(context, state.scanResult)
                                }) { Text("打开链接") }
                                OutlinedButton(onClick = {
                                    vm.updateQrInput(state.scanResult)
                                    com.ertyu.model.QrCodeHolder.state.update {
                                        it.copy(mode = 0, message = null)
                                    }
                                }) { Text("去生成") }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { requestCamera.launch(android.Manifest.permission.CAMERA) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("重新扫描") }
                        }
                    }
                }
            }

            state.message?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
