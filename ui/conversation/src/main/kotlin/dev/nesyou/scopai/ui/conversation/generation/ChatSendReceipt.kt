package dev.nesyou.scopai.ui.conversation.generation

/** Retained acceptance result, consumed only by the draft screen that initiated the send. */
data class ChatSendReceipt(
    val receiptId: String,
    val sourceId: String?,
    val conversationId: String,
    val content: String,
)
