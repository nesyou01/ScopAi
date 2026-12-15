package dev.nesyou.scopai.data.chat.local.daos

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import dev.nesyou.scopai.data.chat.dto.PendingReplyDto
import dev.nesyou.scopai.data.chat.local.entities.ConversationEntity
import dev.nesyou.scopai.data.chat.local.entities.MessageEntity
import dev.nesyou.scopai.domain.chat.model.Conversation
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ChatDao {
    @Query(
        """
        SELECT id, title, created_at AS createdAt, updated_at AS updatedAt
        FROM conversations
        WHERE instr(lower(title), lower(:query)) > 0
            OR EXISTS (
                SELECT 1 FROM messages
                WHERE conversation_id = conversations.id
                    AND instr(lower(content), lower(:query)) > 0
            )
        ORDER BY id IN (:pinnedIds) DESC, updated_at DESC, id ASC
        """
    )
    abstract fun conversationsPagingSource(
        query: String = "",
        pinnedIds: List<String> = emptyList(),
    ): PagingSource<Int, Conversation>

    @Query("UPDATE conversations SET title = :title WHERE id = :conversationId")
    abstract suspend fun renameConversation(conversationId: String, title: String)

    @Query("SELECT * FROM conversations ORDER BY updated_at DESC, id ASC")
    abstract fun observeConversations(): Flow<List<ConversationEntity>>

    @Query(
        """
        SELECT id, conversation_id AS conversationId, position, role, content, status,
            created_at AS createdAt
        FROM messages WHERE conversation_id = :conversationId
        ORDER BY position DESC
        """
    )
    abstract fun messagesPagingSource(conversationId: String): PagingSource<Int, Message>

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY position ASC")
    abstract fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    abstract suspend fun deleteConversation(conversationId: String)

    @Query("SELECT * FROM conversations WHERE id = :id")
    protected abstract suspend fun getConversation(id: String): ConversationEntity?

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY position DESC LIMIT 1")
    protected abstract suspend fun lastMessage(conversationId: String): MessageEntity?

    @Insert
    protected abstract suspend fun insertConversation(conversation: ConversationEntity)

    @Insert
    protected abstract suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("UPDATE conversations SET updated_at = MAX(updated_at, :now) WHERE id = :id")
    protected abstract suspend fun touch(id: String, now: Long)

    @Query(
        """
        UPDATE messages SET content = :content, status = :status
        WHERE id = :messageId AND conversation_id = :conversationId
        AND attempt_id = :attemptId AND status = 'GENERATING' AND role = 'ASSISTANT'
    """
    )
    protected abstract suspend fun writeReply(
        conversationId: String,
        messageId: String,
        attemptId: String,
        content: String,
        status: MessageStatus,
    ): Int

    @Query(
        """
        UPDATE messages SET status = 'CANCELLED'
        WHERE conversation_id = :conversationId AND role = 'ASSISTANT' AND status = 'GENERATING'
    """
    )
    protected abstract suspend fun cancelGenerating(conversationId: String): Int

    @Query("UPDATE messages SET content = '', status = 'GENERATING', attempt_id = :attemptId WHERE id = :id")
    protected abstract suspend fun restartReply(id: String, attemptId: String)

    @Transaction
    open suspend fun saveMessage(
        conversationId: String?,
        newConversationId: String,
        messageId: String,
        content: String,
        now: Long,
    ): String {
        require(content.isNotBlank()) { "A message must contain text" }
        val id = conversationId ?: newConversationId
        if (conversationId == null) {
            insertConversation(ConversationEntity(id, content.trim().take(80), now, now))
        } else {
            checkNotNull(getConversation(id)) { "Conversation does not exist" }
        }
        val last = lastMessage(id)
        check(last?.status != MessageStatus.GENERATING) { "A reply is already generating" }
        insertMessages(
            listOf(
                MessageEntity(
                    messageId, id, last?.position?.plus(1) ?: 0L, MessageRole.USER, content,
                    MessageStatus.COMPLETE, now, null,
                ),
            ),
        )
        touch(id, now)
        return id
    }

    @Transaction
    open suspend fun send(
        conversationId: String?,
        newConversationId: String,
        userMessageId: String,
        assistantMessageId: String,
        attemptId: String,
        content: String,
        now: Long,
    ): PendingReplyDto {
        require(content.isNotBlank()) { "A message must contain text" }
        val id = conversationId ?: newConversationId
        if (conversationId == null) {
            insertConversation(ConversationEntity(id, content.trim().take(80), now, now))
        } else {
            checkNotNull(getConversation(id)) { "Conversation does not exist" }
        }
        val last = lastMessage(id)
        check(last?.status != MessageStatus.GENERATING) { "A reply is already generating" }
        val position = last?.position?.plus(1) ?: 0L
        insertMessages(
            listOf(
                MessageEntity(
                    userMessageId, id, position, MessageRole.USER, content,
                    MessageStatus.COMPLETE, now, null
                ),
                MessageEntity(
                    assistantMessageId, id, position + 1, MessageRole.ASSISTANT, "",
                    MessageStatus.GENERATING, now, attemptId
                ),
            ),
        )
        touch(id, now)
        return PendingReplyDto(id, assistantMessageId, attemptId)
    }

    @Transaction
    open suspend fun updateReply(
        reply: PendingReplyDto,
        content: String,
        status: MessageStatus,
        now: Long,
    ): Boolean {
        val updated =
            writeReply(reply.conversationId, reply.messageId, reply.attemptId, content, status) == 1
        if (updated) touch(reply.conversationId, now)
        return updated
    }

    @Transaction
    open suspend fun cancelPendingReply(conversationId: String, now: Long): Boolean {
        val cancelled = cancelGenerating(conversationId) > 0
        if (cancelled) touch(conversationId, now)
        return cancelled
    }

    @Transaction
    open suspend fun retry(conversationId: String, attemptId: String, now: Long): PendingReplyDto {
        val message = checkNotNull(lastMessage(conversationId)) { "Conversation has no reply" }
        check(
            message.role == MessageRole.ASSISTANT &&
                    (message.status == MessageStatus.FAILED || message.status == MessageStatus.CANCELLED)
        ) { "Only the latest failed or cancelled reply can be retried" }
        restartReply(message.id, attemptId)
        touch(conversationId, now)
        return PendingReplyDto(conversationId, message.id, attemptId)
    }
}
