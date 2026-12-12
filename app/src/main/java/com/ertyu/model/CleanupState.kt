package com.ertyu.model

import com.ertyu.engine.EmptyTarget
import com.ertyu.engine.RenameRecord
import kotlinx.coroutines.flow.MutableStateFlow

data class EmptyCleanState(
    val visible: Boolean = false,
    val targets: List<EmptyTarget> = emptyList(),
    val selected: Set<String> = emptySet(),
    val scanning: Boolean = false,
    val done: Boolean = false
)

data class RenameHistoryState(
    val visible: Boolean = false,
    val busy: Boolean = false
)

data class TopFoldersState(
    val visible: Boolean = false,
    val title: String = "",
    val items: List<Pair<String, Long>> = emptyList(),
    val busy: Boolean = false
)

object CleanupToolsHolder { val tool = MutableStateFlow("") }

object EmptyCleanHolder { val state = MutableStateFlow(EmptyCleanState()) }
object RenameHistoryHolder { val state = MutableStateFlow(RenameHistoryState()) }
object TopFoldersHolder { val state = MutableStateFlow(TopFoldersState()) }
