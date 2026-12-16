package dev.nesyou.scopai.ui.conversation.generation

data class ChatGenerationState(
    val conversationId: String? = null,
    val modelId: String? = null,
    val isRunning: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: Int? = null,
)
