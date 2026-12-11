package dev.nesyou.scopai.domain.chat.model

/** Identifies one generation attempt; retain this value for all of its updates. */
data class PendingReply(
    val conversationId: String,
    val messageId: String,
    val attemptId: String,
)
