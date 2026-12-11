package dev.nesyou.scopai.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ChatStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun databaseContainsConversationAndMessageTables() = runTest {
        val name = "chat-" + UUID.randomUUID() + ".db"
        try {
            val database = createScopAiDatabase(
                Room.databaseBuilder(context, ScopAiDatabase::class.java, name),
                Dispatchers.IO,
            )
            try {
                database.aiModelDao().getAll().first()
                BundledSQLiteDriver().open(context.getDatabasePath(name).absolutePath).use { connection ->
                    connection.prepare(
                        "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name IN ('conversations', 'messages')"
                    ).use { statement ->
                        statement.step()
                        assertEquals(2L, statement.getLong(0))
                    }
                }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
