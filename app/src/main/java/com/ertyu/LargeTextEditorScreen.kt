package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ertyu.model.LargeTextEditorHolder
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.EventReceiver
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 大文本编辑器（sora-editor）：按行虚拟渲染，编辑/保存都不产生整文件字符串副本 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeTextEditorScreen(vm: MainViewModel) {
    val state by LargeTextEditorHolder.state.collectAsState()
    val cs = MaterialTheme.colorScheme
    val bg = cs.background.toArgb()
    val fg = cs.onSurface.toArgb()
    val variant = cs.surfaceVariant.toArgb()
    val muted = cs.onSurfaceVariant.toArgb()
    val primary = cs.primary.toArgb()
    val selection = cs.primary.copy(alpha = 0.32f).toArgb()

    var editor by remember { mutableStateOf<CodeEditor?>(null) }
    var appliedVersion by remember { mutableStateOf(0) }
    var appliedFont by remember { mutableStateOf(-1f) }
    var showDiscard by remember { mutableStateOf(false) }
    var findVisible by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    var matchIndex by remember { mutableStateOf(-1) }
    var searching by remember { mutableStateOf(false) }

    BackHandler {
        if (state.dirty) showDiscard = true else vm.closeLargeTextEditor()
    }

    LaunchedEffect(state.contentVersion, editor) {
        val ed = editor ?: return@LaunchedEffect
        val content = LargeTextEditorSession.content ?: return@LaunchedEffect
        if (state.contentVersion > appliedVersion) {
            ed.setText(content, true, null)
            appliedVersion = state.contentVersion
        }
    }

    LaunchedEffect(findVisible, query) {
        if (!findVisible || query.isEmpty()) {
            matches = emptyList()
            matchIndex = -1
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(250)
        val content = LargeTextEditorSession.content
        val found = if (content == null) emptyList() else findLargeTextMatches(content, query)
        matches = found
        matchIndex = if (found.isEmpty()) -1 else 0
        searching = false
        val ed = editor
        if (ed != null && found.isNotEmpty()) {
            val m = found[0]
            ed.setSelectionRegion(m.first, m.second, m.first, m.second + query.length, true)
            ed.ensureSelectionVisible()
        }
    }

    fun goToMatch(index: Int) {
        val ed = editor ?: return
        if (matches.isEmpty() || query.isEmpty()) return
        val i = ((index % matches.size) + matches.size) % matches.size
        matchIndex = i
        val m = matches[i]
        ed.setSelectionRegion(m.first, m.second, m.first, m.second + query.length, true)
        ed.ensureSelectionVisible()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.fileName.ifBlank { "大文本编辑器" } + if (state.dirty) " *" else "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (state.dirty) showDiscard = true else vm.closeLargeTextEditor() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.largeTextEditorUndo() }, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销")
                    }
                    IconButton(onClick = { vm.largeTextEditorRedo() }, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "重做")
                    }
                    IconButton(onClick = { findVisible = !findVisible }) {
                        Icon(Icons.Default.Search, contentDescription = "查找")
                    }
                    IconButton(onClick = { vm.decreaseLargeTextEditorFont() }) {
                        Icon(Icons.Default.Remove, contentDescription = "缩小")
                    }
                    IconButton(onClick = { vm.increaseLargeTextEditorFont() }) {
                        Icon(Icons.Default.Add, contentDescription = "放大")
                    }
                    IconButton(onClick = { vm.saveLargeTextEditor() }, enabled = state.dirty && !state.saving) {
                        Icon(Icons.Default.Check, contentDescription = "保存")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (findVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("查找") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            searching -> "搜索中…"
                            matches.isEmpty() -> "0/0"
                            else -> "${matchIndex + 1}/${matches.size}${if (matches.size >= 5000) "+" else ""}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    IconButton(onClick = { goToMatch(matchIndex - 1) }, enabled = matches.isNotEmpty()) {
                        Text("↑", style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = { goToMatch(matchIndex + 1) }, enabled = matches.isNotEmpty()) {
                        Text("↓", style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = {
                        findVisible = false
                        query = ""
                        matches = emptyList()
                        matchIndex = -1
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "关闭查找")
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    state.error != null -> Column(
                        Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { vm.closeLargeTextEditor() }) { Text("返回") }
                    }
                    else -> AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val ed = CodeEditor(ctx)
                            ed.setTypefaceText(Typeface.MONOSPACE)
                            ed.setTextSize(state.fontSize)
                            ed.setLineSpacing(0f, 1.12f)
                            ed.setWordwrap(true)
                            ed.setTabWidth(4)
                            ed.setUndoEnabled(true)
                            ed.setLineNumberEnabled(true)
                            ed.setHighlightCurrentLine(true)
                            ed.setColorScheme(EditorColorScheme().apply {
                                setColor(EditorColorScheme.WHOLE_BACKGROUND, bg)
                                setColor(EditorColorScheme.TEXT_NORMAL, fg)
                                setColor(EditorColorScheme.LINE_NUMBER, muted)
                                setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, bg)
                                setColor(EditorColorScheme.LINE_NUMBER_CURRENT, primary)
                                setColor(EditorColorScheme.LINE_DIVIDER, variant)
                                setColor(EditorColorScheme.CURRENT_LINE, variant)
                                setColor(EditorColorScheme.SELECTED_TEXT_BACKGROUND, selection)
                                setColor(EditorColorScheme.SELECTION_HANDLE, primary)
                                setColor(EditorColorScheme.SELECTION_INSERT, primary)
                                setColor(EditorColorScheme.TEXT_SELECTED, fg)
                                setColor(EditorColorScheme.NON_PRINTABLE_CHAR, muted)
                                setColor(EditorColorScheme.SCROLL_BAR_THUMB, muted)
                                setColor(EditorColorScheme.SCROLL_BAR_TRACK, variant)
                                setColor(EditorColorScheme.TEXT_ACTION_WINDOW_BACKGROUND, variant)
                                setColor(EditorColorScheme.TEXT_ACTION_WINDOW_ICON_COLOR, fg)
                                setColor(EditorColorScheme.MATCHED_TEXT_BACKGROUND, selection)
                            })
                            ed.subscribeEvent(
                                ContentChangeEvent::class.java,
                                EventReceiver<ContentChangeEvent> { event, _ ->
                                    if (event.action != ContentChangeEvent.ACTION_SET_NEW_TEXT) {
                                        vm.onLargeTextEditorContentChanged(ed)
                                    }
                                }
                            )
                            ed.subscribeEvent(
                                SelectionChangeEvent::class.java,
                                EventReceiver<SelectionChangeEvent> { _, _ ->
                                    vm.updateLargeTextEditorCursor(
                                        ed.cursor.leftLine + 1,
                                        ed.cursor.leftColumn + 1
                                    )
                                }
                            )
                            LargeTextEditorSession.editor = ed
                            editor = ed
                            ed
                        },
                        update = { ed ->
                            if (appliedFont != state.fontSize) {
                                appliedFont = state.fontSize
                                ed.setTextSize(state.fontSize)
                            }
                        }
                    )
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "行 ${state.cursorLine}, 列 ${state.cursorColumn}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${state.lineCount} 行 · ${state.charCount} 字符 · ${state.charsetName}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text("有未保存的修改") },
            text = { Text("要保存修改后再退出吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    vm.saveLargeTextEditor(closeAfter = true)
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscard = false
                    vm.closeLargeTextEditor()
                }) { Text("不保存") }
            }
        )
    }
}

/** 按行扫描当前 Content 查找所有匹配位置（后台线程，最多 5000 个） */
private suspend fun findLargeTextMatches(
    content: Content,
    query: String,
    limit: Int = 5000
): List<Pair<Int, Int>> = withContext(Dispatchers.Default) {
    val out = ArrayList<Pair<Int, Int>>()
    if (query.isEmpty()) return@withContext out
    val lines = content.lineCount
    for (line in 0 until lines) {
        val text = try {
            content.getLineString(line)
        } catch (_: Exception) {
            break
        }
        var from = 0
        while (true) {
            val idx = text.indexOf(query, from)
            if (idx < 0) break
            out.add(Pair(line, idx))
            if (out.size >= limit) return@withContext out
            from = idx + query.length
        }
    }
    out
}
