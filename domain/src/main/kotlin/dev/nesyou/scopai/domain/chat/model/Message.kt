package dev.nesyou.scopai.domain.chat.model

data class Message(
    val id: String,
    val conversationId: String,
    val position: Long,
    val role: MessageRole,
    val content: String,
    val status: MessageStatus,
    val createdAt: Long,
)
