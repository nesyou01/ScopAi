package dev.nesyou.scopai.ui.conversation.chat

import androidx.compose.foundation.text.input.TextFieldState
import androidx.paging.PagingData
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationState
import kotlinx.coroutines.flow.Flow

data class ChatState(
    val models: ImmutableList<AiModel>?,
    val eventSink: (ChatEvent) -> Unit = {},
    val selectedModel: AiModel? = null,
    val messages: Flow<PagingData<Message>>? = null,
    val draft: TextFieldState = TextFieldState(),
    val saving: Boolean = false,
    val generation: ChatGenerationState = ChatGenerationState(),
) : CircuitUiState {
    val downloadedCount: Int
        get() = models?.count { it.download.status == DownloadStatus.DOWNLOADED } ?: 0
}

sealed interface ChatEvent : CircuitUiEvent {
    data object Send : ChatEvent
    data object Stop : ChatEvent
    data object Retry : ChatEvent
    data object ShowModels : ChatEvent
    data class ChangeDraft(val text: String) : ChatEvent
}
