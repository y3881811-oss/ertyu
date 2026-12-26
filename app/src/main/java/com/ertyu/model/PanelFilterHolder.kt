package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 当前目录就地过滤（每个面板一个关键词），不影响全局搜索。
 * 只按文件名包含匹配，忽略大小写；关键词为空时不过滤。
 */
object PanelFilterHolder {
    private val _left = MutableStateFlow("")
    private val _right = MutableStateFlow("")
    fun flow(isLeft: Boolean) = if (isLeft) _left else _right
    fun get(isLeft: Boolean): String = (if (isLeft) _left else _right).value
    fun set(isLeft: Boolean, query: String) {
        (if (isLeft) _left else _right).value = query
    }
    fun clear(isLeft: Boolean) = set(isLeft, "")
}
