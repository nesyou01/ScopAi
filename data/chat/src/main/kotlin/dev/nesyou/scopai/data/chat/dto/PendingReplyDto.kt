package dev.nesyou.scopai.data.chat.dto

data class PendingReplyDto(
    val conversationId: String,
    val messageId: String,
    val attemptId: String,
)
