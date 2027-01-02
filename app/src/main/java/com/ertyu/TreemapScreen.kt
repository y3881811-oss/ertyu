package com.ertyu

import com.ertyu.TopAppBar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.TreemapNode
import com.ertyu.model.TreemapHolder
import kotlin.math.max

private val PALETTE = listOf(
    Color(0xFF5B8DEF), Color(0xFF4CAF50), Color(0xFFFFA726), Color(0xFFAB47BC),
    Color(0xFF26A69A), Color(0xFFEF5350), Color(0xFF8D6E63), Color(0xFF78909C)
)

private data class Slice(val node: TreemapNode, val rect: Rect, val colorIndex: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreemapScreen(vm: MainViewModel) {
    val state by TreemapHolder.state.collectAsState()
    val textMeasurer = rememberTextMeasurer()

    BackHandler { vm.exitTreemap() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium)
                        Text(
                            "共 ${ItemSizeEngine.format(state.totalSize)} · ${state.nodes.size} 项",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.exitTreemap() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回上级")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }
            if (state.nodes.isEmpty() && !state.busy) {
                Text(
                    "这个目录没有可统计的内容",
                    Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                var canvasSize by remember { mutableStateOf(Size.Zero) }
                val slices: List<Slice> = remember(state.nodes, canvasSize) {
                    if (canvasSize.width <= 0f || canvasSize.height <= 0f) emptyList()
                    else computeSlices(state.nodes, Rect(0f, 0f, canvasSize.width, canvasSize.height))
                }

                Canvas(
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        .pointerInput(slices) {
                            detectTapGestures { offset: Offset ->
                                val hit = slices.firstOrNull { it.rect.contains(offset) }
                                if (hit != null) vm.enterTreemap(hit.node)
                            }
                        }
                ) {
                    slices.forEach { slice ->
                        val c = PALETTE[slice.colorIndex % PALETTE.size]
                        drawRect(
                            color = c.copy(alpha = 0.85f),
                            topLeft = slice.rect.topLeft,
                            size = slice.rect.size
                        )
                        drawRect(
                            color = Color.Black.copy(alpha = 0.25f),
                            topLeft = slice.rect.topLeft,
                            size = slice.rect.size,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                        )
                        if (slice.rect.width > 90f && slice.rect.height > 40f) {
                            drawLabel(textMeasurer, slice, Color.White)
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(
    measurer: TextMeasurer,
    slice: Slice,
    color: Color
) {
    val text = slice.node.name
    val sizeText = ItemSizeEngine.format(slice.node.size)
    val layout = measurer.measure(
        text,
        style = TextStyle(color = color, fontSize = 11.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = max(20, slice.rect.width.toInt() - 8))
    )
    drawText(layout, topLeft = Offset(slice.rect.left + 4f, slice.rect.top + 3f))
    if (slice.rect.height > 40f) {
        val l2 = measurer.measure(
            sizeText,
            style = TextStyle(color = color.copy(alpha = 0.85f), fontSize = 9.sp),
            maxLines = 1
        )
        drawText(l2, topLeft = Offset(slice.rect.left + 4f, slice.rect.top + 5f + layout.size.height))
    }
}

/** 简单的 slice-and-dice：按面积对半分，长边切分 */
private fun computeSlices(nodes: List<TreemapNode>, rect: Rect): List<Slice> {
    val total = nodes.sumOf { it.size }.coerceAtLeast(1L)
    val out = ArrayList<Slice>(nodes.size)
    var index = 0

    fun split(list: List<TreemapNode>, r: Rect) {
        if (list.isEmpty() || r.width < 1f || r.height < 1f) return
        if (list.size == 1) {
            val n = list[0]
            out.add(Slice(n, r, index++))
            return
        }
        val sum = list.sumOf { it.size }.coerceAtLeast(1L)
        var acc = 0L
        var cut = 1
        for (i in 0 until list.size - 1) {
            acc += list[i].size
            cut = i + 1
            if (acc * 2 >= sum) break
        }
        val a = list.subList(0, cut)
        val b = list.subList(cut, list.size)
        val frac = a.sumOf { it.size }.toFloat() / sum.toFloat()

        if (r.width >= r.height) {
            val w = r.width * frac
            split(a, Rect(r.left, r.top, r.left + w, r.bottom))
            split(b, Rect(r.left + w, r.top, r.right, r.bottom))
        } else {
            val h = r.height * frac
            split(a, Rect(r.left, r.top, r.right, r.top + h))
            split(b, Rect(r.left, r.top + h, r.right, r.bottom))
        }
    }

    split(nodes, rect)
    return out
}
