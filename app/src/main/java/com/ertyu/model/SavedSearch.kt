package com.ertyu.model

import kotlinx.coroutines.flow.MutableStateFlow

/** 智能文件夹 = 一条保存下来的搜索条件，点一下即可重新执行 */
data class SavedSearch(
    val name: String,
    val query: String,
    val rootPath: String,
    val filter: SearchFilter = SearchFilter(),
    val regex: Boolean = false
) {
    /** 展示用的条件摘要 */
    val summary: String
        get() = buildString {
            append(query.ifBlank { "（空关键词）" })
            if (!filter.isDefault) {
                append(" · ")
                if (filter.kind != FileKindFilter.ALL) append(filter.kind.label)
                if (filter.minSizeMb > 0) append(" >${filter.minSizeMb}MB")
                if (filter.modifiedWithinDays > 0) append(" 近${filter.modifiedWithinDays}天")
            }
            if (regex) append(" · 正则")
        }
}

object SavedSearchHolder {
    val items = MutableStateFlow<List<SavedSearch>>(emptyList())
}
