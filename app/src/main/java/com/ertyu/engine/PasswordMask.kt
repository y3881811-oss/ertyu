@file:Suppress("DEPRECATION")
package com.ertyu.engine

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * 替代已弃用的 PasswordVisualTransformation：把每个字符显示成圆点。
 * 行为与旧版一致（一个字符一个圆点），但不用弃用的构造器。
 */
object PasswordMask : VisualTransformation {
    private const val DOT = "\u2022" // •

    override fun filter(text: AnnotatedString): TransformedText {
        val masked = AnnotatedString(DOT.repeat(text.text.length))
        return TransformedText(
            masked,
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int = offset
                override fun transformedToOriginal(offset: Int): Int =
                    offset.coerceAtMost(text.text.length)
            }
        )
    }
}
