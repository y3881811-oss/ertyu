package com.ertyu.model

import com.ertyu.engine.ColorView
import com.ertyu.engine.NoteView
import com.ertyu.engine.TrashSummary
import kotlinx.coroutines.flow.MutableStateFlow

data class TagOverviewState(
    val visible: Boolean = false,
    val notes: List<NoteView> = emptyList(),
    val colors: List<ColorView> = emptyList(),
    val trash: TrashSummary? = null,
    val noteSearch: String = ""
)

object TagOverviewHolder { val state = MutableStateFlow(TagOverviewState()) }
