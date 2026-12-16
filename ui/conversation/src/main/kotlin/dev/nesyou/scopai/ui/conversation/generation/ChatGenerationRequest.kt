package dev.nesyou.scopai.ui.conversation.generation

import dev.nesyou.scopai.domain.chat.model.PendingReply
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn

internal data class ChatGenerationRequest(
    val pendingReply: PendingReply,
    val inferenceModel: InferenceModel,
    val prompt: String,
    val history: List<InferenceTurn>,
)
