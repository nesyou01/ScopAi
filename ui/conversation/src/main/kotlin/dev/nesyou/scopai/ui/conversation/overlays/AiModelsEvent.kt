package dev.nesyou.scopai.ui.conversation.overlays

sealed interface AiModelsEvent {
    data class Download(val modelId: String) : AiModelsEvent
    data class Cancel(val modelId: String) : AiModelsEvent
    data class Retry(val modelId: String) : AiModelsEvent
    data class Remove(val modelId: String) : AiModelsEvent
    data class Use(val modelId: String) : AiModelsEvent

    data object Dismiss : AiModelsEvent
}
