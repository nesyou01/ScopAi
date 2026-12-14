package dev.nesyou.scopai.database

import androidx.paging.testing.asSnapshot
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.data.chat.paging.ConversationsPager
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConversationPagingTest {
    @Test
    fun historyLoadsAcrossPageBoundariesWithStableTimestampTies() = runTest {
        withDatabase { dao ->
            seed(dao)
            val conversations = ConversationsPager(dao)(pageSize = 2)
                .flow.asSnapshot { appendScrollWhile { true } }

            assertEquals(listOf("a", "b", "c", "old"), conversations.map { it.id })
            assertEquals(listOf("A", "B", "C", "Old"), conversations.map { it.title })
        }
    }

    @Test
    fun historyRefreshesAfterAReplyMovesAnOlderConversationAndAfterDeletion() = runTest {
        withDatabase { dao ->
            val older = dao.send(null, "old", "u-old", "a-old", "t-old", "Old", 100)
            dao.send(null, "new", "u-new", "a-new", "t-new", "New", 200)
            val pager = ConversationsPager(dao)(pageSize = 2)

            val updated = pager.flow.asSnapshot {
                dao.updateReply(older, "Answer", MessageStatus.COMPLETE, 300)
                refresh()
                appendScrollWhile { true }
            }
            assertEquals(listOf("old", "new"), updated.map { it.id })
            assertEquals(300L, updated.first().updatedAt)

            val remaining = pager.flow.asSnapshot {
                dao.deleteConversation("old")
                refresh()
                appendScrollWhile { true }
            }
            assertEquals(listOf("new"), remaining.map { it.id })
        }
    }

    @Test
    fun emptyHistoryHasNoItems() = runTest {
        withDatabase { dao ->
            val conversations = ConversationsPager(dao)()
                .flow.asSnapshot { appendScrollWhile { true } }
            assertEquals(emptyList<String>(), conversations.map { it.id })
        }
    }

    @Test
    fun searchFindsMessagesBeyondTheFirstPageAndPinsSortBeforeRecentChats() = runTest {
        withDatabase { dao ->
            seed(dao)
            dao.cancelPendingReply("old", 100)
            val oldest = dao.send("old", "unused", "u-next", "a-next", "t-next", "Needle in a message", 50)
            dao.updateReply(oldest, "Done", MessageStatus.COMPLETE, 50)

            val matches = ConversationsPager(dao)(pageSize = 1, query = "needle")
                .flow.asSnapshot { appendScrollWhile { true } }
            assertEquals(listOf("old"), matches.map { it.id })

            val pinned = ConversationsPager(dao)(pageSize = 1, pinnedIds = listOf("old"))
                .flow.asSnapshot { appendScrollWhile { true } }
            assertEquals(listOf("old", "a", "b", "c"), pinned.map { it.id })
        }
    }

    @Test
    fun renamedConversationAppearsInSearchAndRejectsBlankTitles() = runTest {
        withDatabase { dao ->
            seed(dao)
            val repository = dev.nesyou.scopai.data.chat.repository.DefaultChatRepository(dao)
            repository.renameConversation("old", "Renamed")
            val matches = ConversationsPager(dao)(query = "renamed")
                .flow.asSnapshot { appendScrollWhile { true } }
            assertEquals(listOf("old"), matches.map { it.id })
            assertEquals("Renamed", matches.single().title)
            try {
                repository.renameConversation("old", "  ")
                org.junit.Assert.fail("Blank conversation titles must be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        }
    }

    private suspend fun seed(dao: ChatDao) {
        dao.send(null, "old", "u-old", "a-old", "t-old", "Old", 100)
        for (id in listOf("c", "b", "a")) {
            dao.send(null, id, "u-$id", "a-$id", "t-$id", id.uppercase(), 200)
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
