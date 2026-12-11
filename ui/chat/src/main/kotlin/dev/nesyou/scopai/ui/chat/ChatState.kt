package dev.nesyou.scopai.ui.chat

import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.model.ImmutableList

data class ChatState(
    val models: ImmutableList<AiModel>?,
    val eventSink: (ChatEvent) -> Unit = {},
    val downloadActionFailed: Boolean = false,
    val selectedModel: AiModel? = null,
) : CircuitUiState


sealed interface ChatEvent : CircuitUiEvent {
    data class DownloadModel(val modelId: String) : ChatEvent
    data class CancelDownload(val modelId: String) : ChatEvent
    data class RetryDownload(val modelId: String) : ChatEvent
    data class DeleteModel(val modelId: String) : ChatEvent
    data class UseModel(val modelId: String) : ChatEvent
    data object DismissDownloadError : ChatEvent
}
