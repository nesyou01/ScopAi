package dev.nesyou.scopai.database

import androidx.paging.PagingSource
import androidx.paging.testing.asSnapshot
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MessagePagingTest {
    @Test
    fun loadsNewestMessagesFirstAcrossPagesWithoutMixingConversations() = runTest {
        withDatabase { dao ->
            var reply = dao.send(null, "one", "u0", "a0", "t0", "First", 300)
            dao.updateReply(reply, "First answer", MessageStatus.COMPLETE, 300)
            reply = dao.send("one", "", "u1", "a1", "t1", "Second", 200)
            dao.updateReply(reply, "Second answer", MessageStatus.COMPLETE, 200)
            reply = dao.send("one", "", "u2", "a2", "t2", "Third", 100)
            dao.updateReply(reply, "Third answer", MessageStatus.COMPLETE, 100)
            dao.send(null, "other", "other-u", "other-a", "other-t", "Other chat", 500)

            val messages = MessagesPager(dao)("one", pageSize = 2)
                .flow.asSnapshot { appendScrollWhile { true } }

            assertEquals(listOf("a2", "u2", "a1", "u1", "a0", "u0"), messages.map { it.id })
            assertEquals(listOf(5L, 4L, 3L, 2L, 1L, 0L), messages.map { it.position })
            assertEquals(setOf("one"), messages.map { it.conversationId }.toSet())
        }
    }

    @Test
    fun streamedReplyInvalidatesTheSourceAndNewPagesReadPersistedContentAndStatus() = runTest {
        withDatabase { dao ->
            val reply = dao.send(null, "one", "user", "assistant", "attempt", "Question", 100)
            val source = dao.messagesPagingSource("one")
            source.load(PagingSource.LoadParams.Refresh(null, 2, true))
            val invalidated = CompletableDeferred<Unit>()
            source.registerInvalidatedCallback { invalidated.complete(Unit) }

            dao.updateReply(reply, "Partial reply", MessageStatus.GENERATING, 200)
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { invalidated.await() }
            }
            val streamed = MessagesPager(dao)("one").flow.asSnapshot()
            assertEquals("Partial reply", streamed.first().content)
            assertEquals(MessageStatus.GENERATING, streamed.first().status)

            dao.updateReply(reply, "Final reply", MessageStatus.COMPLETE, 300)
            val completed = MessagesPager(dao)("one").flow.asSnapshot()
            assertEquals("Final reply", completed.first().content)
            assertEquals(MessageStatus.COMPLETE, completed.first().status)
        }
    }

    @Test
    fun missingConversationHasNoMessagesAndDeletedHistoryCannotLeakIntoAnotherChat() = runTest {
        withDatabase { dao ->
            dao.send(null, "one", "user", "assistant", "attempt", "Question", 100)
            val missing = MessagesPager(dao)("missing").flow.asSnapshot()
            assertEquals(emptyList<String>(), missing.map { it.id })
            dao.deleteConversation("one")
            val deleted = MessagesPager(dao)("one").flow.asSnapshot()
            assertEquals(emptyList<String>(), deleted.map { it.id })
        }
    }

    private suspend fun withDatabase(block: suspend (ChatDao) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java),
            Dispatchers.IO,
        )
        try {
            block(database.chatDao())
        } finally {
            database.close()
        }
    }
}
