package com.ertyu.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.abs
import kotlin.math.sin

/**
 * 主题背景动效（绘在背景图/遮罩之上、内容之下，不拦截触摸）：
 * 1 飘落花瓣 / 2 星光闪烁 / 3 两者。关闭时不占开销。
 */
@Composable
fun ThemeEffects(style: Int) {
    if (style <= 0) return
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val transition = rememberInfiniteTransition(label = "theme_effects")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(12000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "t"
    )
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (style == 1 || style == 3) {
            for (i in 0 until 16) {
                val phase = ((i * 37) % 100) / 100f
                val p = (t + phase) % 1f
                val baseX = ((i * 173) % 100) / 100f * w
                val sway = sin((p * 5f + i) * 2.2f) * 46f
                val x = ((baseX + sway) % w + w) % w
                val y = p * (h + 140f) - 70f
                val len = 14f + (i % 4) * 6f
                val color = when (i % 3) {
                    0 -> primary
                    1 -> secondary
                    else -> tertiary
                }.copy(alpha = 0.34f)
                rotate(degrees = (p * 540f + i * 40f) % 360f, pivot = Offset(x, y)) {
                    drawOval(
                        color = color,
                        topLeft = Offset(x - len / 2f, y - len / 3f),
                        size = Size(len, len / 1.6f)
                    )
                }
            }
        }
        if (style == 2 || style == 3) {
            for (i in 0 until 28) {
                val phase = ((i * 53) % 100) / 100f
                val tw = 0.25f + 0.6f * abs(sin((t + phase) * 6.283f * 2f))
                val x = ((i * 197) % 100) / 100f * w
                val y = ((i * 89) % 100) / 100f * h
                val r = 2.2f + (i % 3) * 1.2f
                val color = when (i % 3) {
                    0 -> primary
                    1 -> secondary
                    else -> tertiary
                }.copy(alpha = tw * 0.7f)
                drawCircle(color = color, radius = r, center = Offset(x, y))
            }
        }
    }
}
