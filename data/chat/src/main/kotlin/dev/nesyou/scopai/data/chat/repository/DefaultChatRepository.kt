package dev.nesyou.scopai.data.chat.repository

import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.data.chat.local.entities.ConversationEntity
import dev.nesyou.scopai.data.chat.local.entities.MessageEntity
import dev.nesyou.scopai.data.chat.mapper.toDomain
import dev.nesyou.scopai.data.chat.mapper.toDto
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.chat.model.PendingReply
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import kotlinx.coroutines.flow.map
import java.util.UUID

class DefaultChatRepository(
    private val chatDao: ChatDao,
) : ChatRepository {
    override fun observeConversations() = chatDao.observeConversations()
        .map { rows ->
            rows.map(ConversationEntity::toDomain)
        }

    override fun observeMessages(conversationId: String) =
        chatDao.observeMessages(conversationId).map { rows ->
            rows.map(MessageEntity::toDomain)
        }

    override suspend fun saveMessage(conversationId: String?, content: String): String =
        chatDao.saveMessage(
            conversationId = conversationId,
            newConversationId = UUID.randomUUID().toString(),
            messageId = UUID.randomUUID().toString(),
            content = content,
            now = System.currentTimeMillis(),
        )

    override suspend fun send(conversationId: String?, content: String): PendingReply {
        require(content.isNotBlank()) { "A message must contain text" }

        return chatDao.send(
            conversationId = conversationId,
            newConversationId = UUID.randomUUID().toString(),
            userMessageId = UUID.randomUUID().toString(),
            assistantMessageId = UUID.randomUUID().toString(),
            attemptId = UUID.randomUUID().toString(),
            content = content,
            now = System.currentTimeMillis(),
        ).toDomain()
    }

    override suspend fun updateReply(
        reply: PendingReply,
        content: String,
        status: MessageStatus,
    ): Boolean = chatDao.updateReply(reply.toDto(), content, status, System.currentTimeMillis())

    override suspend fun retry(conversationId: String): PendingReply =
        chatDao.retry(conversationId, UUID.randomUUID().toString(), System.currentTimeMillis())
            .toDomain()

    override suspend fun cancelPendingReply(conversationId: String): Boolean =
        chatDao.cancelPendingReply(conversationId, System.currentTimeMillis())

    override suspend fun renameConversation(conversationId: String, title: String) {
        require(title.isNotBlank()) { "A conversation title must contain text" }
        chatDao.renameConversation(conversationId, title.trim())
    }

    override suspend fun deleteConversation(conversationId: String) =
        chatDao.deleteConversation(conversationId)
}
