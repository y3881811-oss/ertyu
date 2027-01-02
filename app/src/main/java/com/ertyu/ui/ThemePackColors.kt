package com.ertyu.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.ertyu.engine.ThemePalette

/** 把主题包调色板套到 Material ColorScheme 上（自动推导 on 色与容器色） */
object ThemePackColors {

    fun apply(base: ColorScheme, p: ThemePalette, dark: Boolean): ColorScheme {
        val primary = if (p.primary != 0L) Color(p.primary) else base.primary
        val secondary = if (p.secondary != 0L) Color(p.secondary) else primary
        val tertiary = if (p.tertiary != 0L) Color(p.tertiary) else secondary
        val background = if (p.background != 0L) Color(p.background) else base.background
        val surface = if (p.surface != 0L) Color(p.surface) else background
        val outline = if (p.outline != 0L) Color(p.outline) else base.outline
        val text = if (p.text != 0L) Color(p.text) else base.onSurface
        val alpha = if (dark) 0.30f else 0.16f
        val pk = primary.copy(alpha = alpha).compositeOver(surface)
        val sk = secondary.copy(alpha = alpha).compositeOver(surface)
        val tk = tertiary.copy(alpha = alpha).compositeOver(surface)
        return base.copy(
            primary = primary,
            onPrimary = contrastOn(primary),
            primaryContainer = pk,
            onPrimaryContainer = contrastOn(pk),
            secondary = secondary,
            onSecondary = contrastOn(secondary),
            secondaryContainer = sk,
            onSecondaryContainer = contrastOn(sk),
            tertiary = tertiary,
            onTertiary = contrastOn(tertiary),
            tertiaryContainer = tk,
            onTertiaryContainer = contrastOn(tk),
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            onSurfaceVariant = text.copy(alpha = 0.72f),
            outline = outline,
            outlineVariant = outline.copy(alpha = 0.55f),
            surfaceTint = primary,
            inversePrimary = primary
        )
    }

    /** 组件（卡片/对话框/抽屉/菜单等）面板不透明度：percent < 100 时让背景图透出来 */
    fun withPanelAlpha(s: ColorScheme, percent: Int): ColorScheme {
        val a = percent.coerceIn(40, 100) / 100f
        if (a >= 1f) return s
        return s.copy(
            surfaceVariant = s.surfaceVariant.copy(alpha = a),
            surfaceContainerLowest = s.surfaceContainerLowest.copy(alpha = a),
            surfaceContainerLow = s.surfaceContainerLow.copy(alpha = a),
            surfaceContainer = s.surfaceContainer.copy(alpha = a),
            surfaceContainerHigh = s.surfaceContainerHigh.copy(alpha = a),
            surfaceContainerHighest = s.surfaceContainerHighest.copy(alpha = a),
            surfaceBright = s.surfaceBright.copy(alpha = a),
            surfaceDim = s.surfaceDim.copy(alpha = a)
        )
    }

    private fun contrastOn(c: Color): Color =
        if (c.luminance() > 0.45f) Color(0xFF1B1B1B) else Color(0xFFFFFFFF)
}
