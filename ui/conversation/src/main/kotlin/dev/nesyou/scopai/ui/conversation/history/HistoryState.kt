package dev.nesyou.scopai.ui.conversation.history

import androidx.paging.PagingData
import com.slack.circuit.subcircuit.SubCircuitUiState
import dev.nesyou.scopai.domain.chat.model.Conversation
import kotlinx.coroutines.flow.Flow

data class HistoryState(
    val conversations: Flow<PagingData<Conversation>>,
    val pinnedIds: List<String> = emptyList(),
    val query: String = "",
    val expandedId: String? = null,
    val renamingId: String? = null,
    val renameDraft: String = "",
    val savingRename: Boolean = false,
    val actionFailed: Boolean = false,
    val eventSink: (HistoryEvent) -> Unit = {},
) : SubCircuitUiState

sealed interface HistoryEvent {
    data class Open(val id: String) : HistoryEvent
    data class ChangeQuery(val query: String) : HistoryEvent
    data class ToggleActions(val id: String) : HistoryEvent
    data class TogglePin(val id: String) : HistoryEvent
    data class Rename(val id: String, val title: String) : HistoryEvent
    data class Delete(val id: String) : HistoryEvent
    data class ChangeRenameDraft(val title: String) : HistoryEvent
    data object ConfirmRename : HistoryEvent
    data object DismissRename : HistoryEvent
    data object DismissError : HistoryEvent
}
