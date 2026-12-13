package dev.nesyou.scopai.ui.conversation.history

import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import dev.nesyou.scopai.domain.model.ImmutableList

data class HistoryState(
    val conversations: ImmutableList<HistoryConversation> = ImmutableList(),
    val savedCount: Int = 0,
    val query: String = "",
    val expandedId: String? = null,
    val renamingId: String? = null,
    val renameDraft: String = "",
    val eventSink: (HistoryEvent) -> Unit = {},
) : CircuitUiState

data class HistoryConversation(
    val id: String,
    val title: String,
    val preview: String,
    val metadata: String,
    val isPinned: Boolean = false,
)

sealed interface HistoryEvent : CircuitUiEvent {
    data class ChangeQuery(val query: String) : HistoryEvent
    data class ToggleActions(val id: String) : HistoryEvent
    data class TogglePin(val id: String) : HistoryEvent
    data class Rename(val id: String) : HistoryEvent
    data class Delete(val id: String) : HistoryEvent
    data class ChangeRenameDraft(val title: String) : HistoryEvent
    data object ConfirmRename : HistoryEvent
    data object DismissRename : HistoryEvent
}
