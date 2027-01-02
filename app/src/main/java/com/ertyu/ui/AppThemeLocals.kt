package com.ertyu.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** 当前主题的按钮形状（默认胶囊 CircleShape；可在设置里换成圆角/小圆角/直角） */
val LocalAppButtonShape = staticCompositionLocalOf<Shape> { CircleShape }

/**
 * 按钮填充风格：0 填充 / 1 浅色（色调）/ 2 描边 / 3 文字
 * 只作用于主要 Button，Tonal/Outlined/Text 按钮保持各自默认配色。
 */
val LocalAppButtonStyle = staticCompositionLocalOf { 0 }

/** 标题栏标题是否居中（设置→外观→标题栏标题居中） */
val LocalTopBarCenterTitle = staticCompositionLocalOf { false }

/** 主题包渐变按钮（主色渐变），null 表示不用渐变 */
data class AppButtonGradient(val brush: Brush, val contentColor: Color)

val LocalAppButtonGradient = staticCompositionLocalOf<AppButtonGradient?> { null }
