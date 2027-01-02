package com.ertyu.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** 自定义主题色：由任意主色推导配套的 onPrimary / primaryContainer 等 */
object ThemeColors {

    fun withCustomPrimary(base: ColorScheme, argb: Long, dark: Boolean): ColorScheme {
        val primary = Color(argb)
        val onPrimary = contrastOn(primary)
        val container = primary.copy(alpha = if (dark) 0.32f else 0.16f).compositeOver(base.surface)
        val onContainer = contrastOn(container)
        return base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = container,
            onSecondaryContainer = onContainer,
            surfaceTint = primary,
            inversePrimary = primary
        )
    }

    private fun contrastOn(c: Color): Color =
        if (c.luminance() > 0.45f) Color(0xFF1B1B1B) else Color(0xFFFFFFFF)

    /** HSV(0..360, 0..1, 0..1) → Compose Color（不依赖 Color.hsv API） */
    fun hsv(h: Float, s: Float, v: Float): Color {
        val c = v * s
        val hh = ((h % 360f + 360f) % 360f) / 60f
        val x = c * (1f - kotlin.math.abs(hh % 2f - 1f))
        val (r, g, b) = when (hh.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = v - c
        return Color(r + m, g + m, b + m, 1f)
    }
}
