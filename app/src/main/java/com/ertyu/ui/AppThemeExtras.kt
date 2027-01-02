package com.ertyu.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/** 界面风格：全局圆角（MaterialTheme.shapes）与字体（MaterialTheme.typography） */
object AppThemeExtras {

    fun shapes(cornerStyle: Int): Shapes = when (cornerStyle) {
        1 -> corner(2, 4, 6, 8, 12, 10, 14, 16)     // 小圆角
        2 -> corner(0, 0, 0, 0, 0, 0, 0, 0)         // 直角
        3 -> corner(10, 14, 18, 22, 28, 24, 30, 34) // 大圆角
        else -> Shapes()
    }

    private fun corner(
        es: Int, s: Int, m: Int, l: Int, el: Int, li: Int, eli: Int, eel: Int
    ): Shapes = Shapes(
        extraSmall = RoundedCornerShape(es.dp),
        small = RoundedCornerShape(s.dp),
        medium = RoundedCornerShape(m.dp),
        large = RoundedCornerShape(l.dp),
        extraLarge = RoundedCornerShape(el.dp),
        largeIncreased = RoundedCornerShape(li.dp),
        extraLargeIncreased = RoundedCornerShape(eli.dp),
        extraExtraLarge = RoundedCornerShape(eel.dp)
    )

    /** fontStyle: 0 系统 / 1 等宽 / 2 衬线；scalePercent: 85..130 */
    fun typography(fontStyle: Int, scalePercent: Int): Typography {
        val base = Typography()
        val s = scalePercent.coerceIn(85, 130) / 100f
        if (fontStyle == 0 && s == 1f) return base
        val ff: FontFamily = when (fontStyle) {
            1 -> FontFamily.Monospace
            2 -> FontFamily.Serif
            else -> FontFamily.Default
        }
        fun TextStyle.fix(): TextStyle {
            val fs = if (fontSize.isSpecified) (fontSize.value * s).sp else fontSize
            val lh = if (lineHeight.isSpecified) (lineHeight.value * s).sp else lineHeight
            return copy(fontFamily = ff, fontSize = fs, lineHeight = lh)
        }
        return base.copy(
            displayLarge = base.displayLarge.fix(),
            displayMedium = base.displayMedium.fix(),
            displaySmall = base.displaySmall.fix(),
            headlineLarge = base.headlineLarge.fix(),
            headlineMedium = base.headlineMedium.fix(),
            headlineSmall = base.headlineSmall.fix(),
            titleLarge = base.titleLarge.fix(),
            titleMedium = base.titleMedium.fix(),
            titleSmall = base.titleSmall.fix(),
            bodyLarge = base.bodyLarge.fix(),
            bodyMedium = base.bodyMedium.fix(),
            bodySmall = base.bodySmall.fix(),
            labelLarge = base.labelLarge.fix(),
            labelMedium = base.labelMedium.fix(),
            labelSmall = base.labelSmall.fix()
        )
    }
}
