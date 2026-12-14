package dev.nesyou.scopai.ui.conversation.chat

import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.model.ImmutableList

data class ChatState(
    val models: ImmutableList<AiModel>?,
    val eventSink: (ChatEvent) -> Unit = {},
    val selectedModel: AiModel? = null,
) : CircuitUiState {
    val downloadedCount: Int
        get() = models?.count { it.download.status == DownloadStatus.DOWNLOADED } ?: 0
}


sealed interface ChatEvent : CircuitUiEvent {
    data object ShowModels : ChatEvent
}
