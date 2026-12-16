package dev.nesyou.scopai.ui.conversation.generation

import dev.nesyou.scopai.domain.chat.model.Conversation
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.chat.model.PendingReply
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

internal class FakeChatRepository : ChatRepository {
    val messages = MutableStateFlow<List<Message>>(emptyList())
    var writes = 0
    var failSave = false
    var acceptanceGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    var deleted = false
    private var sequence = 0
    private var attempt: PendingReply? = null
    override fun observeConversations() = flowOf(emptyList<Conversation>())
    override fun observeMessages(conversationId: String) = messages
    override suspend fun saveMessage(conversationId: String?, content: String): String {
        check(!failSave)
        val acceptedId = conversationId ?: "chat"
        append(acceptedId, MessageRole.USER, content, MessageStatus.COMPLETE)
        acceptanceGate?.await()
        return acceptedId
    }
    override suspend fun send(conversationId: String?, content: String): PendingReply {
        val acceptedId = saveMessage(conversationId, content)
        append(acceptedId, MessageRole.ASSISTANT, "", MessageStatus.GENERATING)
        return PendingReply(acceptedId, messages.value.last().id, "attempt-${++sequence}").also { attempt = it }
    }
    private fun append(conversationId: String, role: MessageRole, content: String, status: MessageStatus) {
        messages.value += Message("message-${++sequence}", conversationId, messages.value.size.toLong(), role, content, status, 0)
    }
    override suspend fun updateReply(reply: PendingReply, content: String, status: MessageStatus): Boolean {
        if (attempt != reply || deleted) return false
        writes++
        messages.value = messages.value.map { if (it.id == reply.messageId) it.copy(content = content, status = status) else it }
        return true
    }
    override suspend fun retry(conversationId: String): PendingReply {
        val last = messages.value.last()
        check(last.status == MessageStatus.FAILED || last.status == MessageStatus.CANCELLED)
        return PendingReply(conversationId, last.id, "attempt-${++sequence}").also {
            attempt = it
            updateReply(it, "", MessageStatus.GENERATING)
        }
    }
    override suspend fun cancelPendingReply(conversationId: String) = error("Recovery excluded")
    override suspend fun renameConversation(conversationId: String, title: String) = Unit
    override suspend fun deleteConversation(conversationId: String) { deleted = true; messages.value = emptyList() }
}
