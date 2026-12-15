package dev.nesyou.scopai.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.data.chat.repository.DefaultChatRepository
import dev.nesyou.scopai.di.AndroidApplicationComponent
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ChatRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun saveOnlyCreatesAndAppendsUserMessagesWithoutAssistantPlaceholders() = runTest {
        withRepository { repository ->
            val id = repository.saveMessage(null, "Hello")
            assertEquals(id, repository.saveMessage(id, "Next"))
            val other = repository.saveMessage(null, "Other")
            val messages = repository.observeMessages(id).first()
            assertEquals(listOf("Hello", "Next"), messages.map { it.content })
            assertEquals(listOf(0L, 1L), messages.map { it.position })
            assertTrue(messages.all { it.role == MessageRole.USER && it.status == MessageStatus.COMPLETE })
            assertEquals("Hello", repository.observeConversations().first().single { it.id == id }.title)
            assertEquals(listOf("Other"), repository.observeMessages(other).first().map { it.content })
        }
    }

    @Test
    fun saveOnlyRejectsBlankMissingAndGeneratingConversations() = runTest {
        withRepository { repository ->
            try {
                repository.saveMessage(null, "  \n ")
                fail("Blank input must be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
            expectIllegalState { repository.saveMessage("missing", "Hello") }
            assertTrue(repository.observeConversations().first().isEmpty())
            val reply = repository.send(null, "Question")
            expectIllegalState { repository.saveMessage(reply.conversationId, "Overlap") }
            assertEquals(2, repository.observeMessages(reply.conversationId).first().size)
        }
    }

    @Test
    fun savedUserMessagesSurviveReopen() = runTest {
        val name = "save-only-" + UUID.randomUUID() + ".db"
        try {
            val id = withRepository(name) { it.saveMessage(null, "こんにちは") }
            withRepository(name) { repository ->
                repository.saveMessage(id, "Again")
                assertEquals(listOf("こんにちは", "Again"),
                    repository.observeMessages(id).first().map { it.content })
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun firstSendCreatesAConversationAndOrderedPairWhileOtherChatsStaySeparate() = runTest {
        withRepository { repository ->
            assertTrue(repository.observeConversations().first().isEmpty())
            val first = repository.send(null, "Hello")
            val other = repository.send(null, "Other chat")
            val history = repository.observeConversations().first()
            assertEquals(2, history.size)
            assertEquals("Hello", history.single { it.id == first.conversationId }.title)
            val messages = repository.observeMessages(first.conversationId).first()
            assertEquals(listOf(0L, 1L), messages.map { it.position })
            assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), messages.map { it.role })
            assertEquals(listOf("Hello", ""), messages.map { it.content })
            assertEquals(listOf(MessageStatus.COMPLETE, MessageStatus.GENERATING), messages.map { it.status })
            assertEquals(first.messageId, messages.last().id)
            assertEquals("Other chat", repository.observeMessages(other.conversationId).first().first().content)
        }
    }

    @Test
    fun terminalReplyRejectsLateUpdatesAndTheNextTurnAppends() = runTest {
        withRepository { repository ->
            val reply = repository.send(null, "Hello")
            assertTrue(repository.updateReply(reply, "Hel"))
            assertTrue(repository.updateReply(reply, "Hello!", MessageStatus.COMPLETE))
            assertFalse(repository.updateReply(reply, "obsolete"))
            val next = repository.send(reply.conversationId, "Next")
            val messages = repository.observeMessages(reply.conversationId).first()
            assertEquals(listOf(0L, 1L, 2L, 3L), messages.map { it.position })
            assertEquals("Hello!", messages[1].content)
            assertEquals(next.messageId, messages.last().id)
        }
    }

    @Test
    fun retryReusesTheLastAssistantRowAndRejectsPreviousAttempt() = runTest {
        withRepository { repository ->
            val original = repository.send(null, "Question")
            repository.updateReply(original, "partial", MessageStatus.FAILED)
            val retried = repository.retry(original.conversationId)
            assertEquals(original.messageId, retried.messageId)
            assertNotEquals(original.attemptId, retried.attemptId)
            assertFalse(repository.updateReply(original, "late", MessageStatus.COMPLETE))
            assertEquals("", repository.observeMessages(original.conversationId).first().last().content)
            assertTrue(repository.updateReply(retried, "answer", MessageStatus.CANCELLED))
            assertEquals(2, repository.observeMessages(original.conversationId).first().size)
            val again = repository.retry(original.conversationId)
            assertTrue(repository.updateReply(again, "done", MessageStatus.COMPLETE))
            expectIllegalState { repository.retry(original.conversationId) }
        }
    }

    @Test
    fun overlappingSendsAndInvalidInputsLeaveHistoryUnchanged() = runTest {
        withRepository { repository ->
            try {
                repository.send(null, "  \n ")
                fail("Blank input must be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
            assertTrue(repository.observeConversations().first().isEmpty())
            expectIllegalState { repository.send("missing", "Hello") }
            val pending = repository.send(null, "First")
            expectIllegalState { repository.send(pending.conversationId, "Second") }
            expectIllegalState { repository.retry(pending.conversationId) }
            assertEquals(2, repository.observeMessages(pending.conversationId).first().size)
        }
    }

    @Test
    fun concurrentSendsAllocateOneWholeTurn() = runTest {
        withRepository { repository ->
            val first = repository.send(null, "First")
            repository.updateReply(first, "Done", MessageStatus.COMPLETE)
            val results = listOf("Second", "Third").map { text ->
                async(Dispatchers.Default) {
                    try {
                        repository.send(first.conversationId, text)
                        true
                    } catch (_: IllegalStateException) {
                        false
                    }
                }
            }.awaitAll()
            assertEquals(1, results.count { it })
            assertEquals(listOf(0L, 1L, 2L, 3L),
                repository.observeMessages(first.conversationId).first().map { it.position })
        }
    }

    @Test
    fun messageFlowEmitsPersistedSnapshotsAndCascadeDeletionIsIsolated() = runTest {
        withRepository { repository ->
            val first = repository.send(null, "First")
            val other = repository.send(null, "Other")
            val emissions = Channel<String>(Channel.BUFFERED)
            val collector = backgroundScope.launch {
                repository.observeMessages(first.conversationId).collect {
                    emissions.send(it.lastOrNull()?.content ?: "deleted")
                }
            }
            try {
                assertEquals("", emissions.receive())
                repository.updateReply(first, "streamed")
                assertEquals("streamed", emissions.receive())
                repository.deleteConversation(first.conversationId)
                assertEquals("deleted", emissions.receive())
                assertEquals(listOf(other.conversationId), repository.observeConversations().first().map { it.id })
                assertEquals(2, repository.observeMessages(other.conversationId).first().size)
                assertFalse(repository.updateReply(first, "late"))
            } finally {
                collector.cancelAndJoin()
                emissions.close()
            }
        }
    }

    @Test
    fun historyAndMessagesSurviveDatabaseReopen() = runTest {
        val name = "reopen-" + UUID.randomUUID() + ".db"
        try {
            val pending = withRepository(name) { repository ->
                val pending = repository.send(null, "こんにちは")
                repository.updateReply(pending, "Saved answer", MessageStatus.CANCELLED)
                pending
            }
            withRepository(name) { repository ->
                assertEquals("こんにちは", repository.observeConversations().first().single().title)
                val messages = repository.observeMessages(pending.conversationId).first()
                assertEquals("Saved answer", messages.last().content)
                assertEquals(MessageStatus.CANCELLED, messages.last().status)
                assertEquals(pending.messageId, repository.retry(pending.conversationId).messageId)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun applicationProvidesSingletonChatRepositoryAndDao() {
        val component = AndroidApplicationComponent.from(context)
        assertSame(component.chatRepository, component.chatRepository)
        assertSame(component.database.chatDao(), component.chatDao)
    }

    @Test
    fun reopenedConversationCanCancelAnInterruptedReplyWithoutItsAttemptHandle() = runTest {
        val name = "interrupted-" + UUID.randomUUID() + ".db"
        try {
            val interrupted = withRepository(name) { repository ->
                val pending = repository.send(null, "Question")
                repository.updateReply(pending, "Partial answer")
                pending
            }
            val conversationId = interrupted.conversationId
            withRepository(name) { repository ->
                assertTrue(repository.cancelPendingReply(conversationId))
                assertFalse(repository.cancelPendingReply(conversationId))
                val message = repository.observeMessages(conversationId).first().last()
                assertEquals("Partial answer", message.content)
                assertEquals(MessageStatus.CANCELLED, message.status)
                assertFalse(repository.updateReply(interrupted, "Late result", MessageStatus.COMPLETE))
                val retried = repository.retry(conversationId)
                assertFalse(repository.updateReply(interrupted, "Obsolete attempt"))
                assertTrue(repository.updateReply(retried, "Recovered", MessageStatus.COMPLETE))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun failedPairInsertionRollsBackTheNewConversation() = runTest {
        val database = createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java), Dispatchers.IO
        )
        try {
            val dao = database.chatDao()
            var rejected = false
            try {
                dao.send(null, "chat", "duplicate", "duplicate", "attempt", "Hello", 100L)
            } catch (_: android.database.SQLException) {
                rejected = true
            } catch (_: androidx.sqlite.SQLiteException) {
                rejected = true
            }
            assertTrue("Duplicate message IDs must fail the transaction", rejected)
            assertTrue(dao.observeConversations().first().isEmpty())
            assertTrue(dao.observeMessages("chat").first().isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun historyUsesUpdateTimeWhileMessagesUsePositionEvenWhenClockMovesBackwards() = runTest {
        val database = createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java), Dispatchers.IO
        )
        try {
            val dao = database.chatDao()
            val first = dao.send(null, "first", "u1", "a1", "t1", "First", 100L)
            dao.send(null, "second", "u2", "a2", "t2", "Second", 200L)
            assertEquals(listOf("second", "first"), dao.observeConversations().first().map { it.id })
            dao.updateReply(first, "Done", MessageStatus.COMPLETE, 300L)
            assertEquals(listOf("first", "second"), dao.observeConversations().first().map { it.id })
            dao.send("first", "unused", "u3", "a3", "t3", "Next", 50L)
            val messages = dao.observeMessages("first").first()
            assertEquals(listOf("u1", "a1", "u3", "a3"), messages.map { it.id })
            assertEquals(300L, dao.observeConversations().first().first().updatedAt)
        } finally {
            database.close()
        }
    }

    private suspend fun expectIllegalState(block: suspend () -> Unit) {
        try {
            block()
            fail("Operation should have been rejected")
        } catch (_: IllegalStateException) {
            // Expected.
        }
    }

    private suspend fun <T> withRepository(
        name: String? = null,
        block: suspend (DefaultChatRepository) -> T,
    ): T {
        val builder = if (name == null) {
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java)
        } else {
            Room.databaseBuilder(context, ScopAiDatabase::class.java, name)
        }
        val database = createScopAiDatabase(builder, Dispatchers.IO)
        return try {
            block(DefaultChatRepository(database.chatDao()))
        } finally {
            database.close()
        }
    }
}
