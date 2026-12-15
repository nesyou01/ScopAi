package dev.nesyou.scopai.domain.chat.repository

import dev.nesyou.scopai.domain.chat.model.Conversation
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.chat.model.PendingReply
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    /**
     * Atomically saves a user message without starting an assistant reply.
     * A null ID creates a conversation. Returns its ID.
     * Rejects blank text, missing conversations and overlapping generation.
     */
    suspend fun saveMessage(conversationId: String?, content: String): String

    fun observeConversations(): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<Message>>

    /**
     * Atomically stores the user message and an assistant placeholder.
     * A null ID creates a conversation. Rejects blank text, missing chats and overlapping sends.
     */
    suspend fun send(conversationId: String?, content: String): PendingReply

    /**
     * Persists a full text snapshot, optionally ending generation.
     * Returns false for a deleted, superseded or already finished attempt.
     * The caller owns generation, cancellation and the frequency of streaming writes.
     */
    suspend fun updateReply(
        reply: PendingReply,
        content: String,
        status: MessageStatus = MessageStatus.GENERATING,
    ): Boolean

    /** Reuses the latest failed/cancelled assistant row; rejects all other states. */
    suspend fun retry(conversationId: String): PendingReply

    /**
     * Ends an interrupted reply while preserving its partial text.
     * Call only after stopping the previous generation owner, including recovery after process death.
     * Returns false if the conversation has no generating reply.
     */
    suspend fun cancelPendingReply(conversationId: String): Boolean

    suspend fun renameConversation(conversationId: String, title: String)

    suspend fun deleteConversation(conversationId: String)
}
