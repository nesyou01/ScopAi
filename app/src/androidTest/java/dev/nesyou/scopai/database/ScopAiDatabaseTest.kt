package dev.nesyou.scopai.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.local.AiModelDatabaseCallback
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.di.AndroidApplicationComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ScopAiDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun modelsCanBeReplacedDeletedAndReopened() = runTest {
        val name = "models-${UUID.randomUUID()}.db"
        val first = model("first")
        val second = model("second").copy(
            quantization = null,
            contextLength = null,
            minLiteRtLmVersion = null,
            capabilities = emptyList(),
            downloadState = DownloadState.PAUSED,
            totalBytes = 2_500_000_000L,
            localPath = "/models/second.litertlm.part",
        )
        try {
            withDatabase(name) { database ->
                val dao = database.aiModelDao()
                assertNull(dao.get("missing"))
                assertEquals(emptyList<AiModelEntity>(), dao.getAll().first())
                dao.upsert(first)
                dao.upsert(second)
                val updated = first.copy(name = "Updated", sizeBytes = 5_000_000_000L)
                dao.upsert(updated)
                assertEquals(updated, dao.get("first"))
                assertEquals(setOf(updated, second), dao.getAll().first().toSet())
                dao.delete("first")
                dao.delete("missing")
                assertNull(dao.get("first"))
                assertEquals(listOf(second), dao.getAll().first())
            }
            withDatabase(name) { database ->
                assertEquals(second, database.aiModelDao().get("second"))
                assertNull(database.aiModelDao().get("first"))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun downloadUpdatesPreserveCatalogAndRejectAnObsoleteAttempt() = runTest {
        val name = "download-" + UUID.randomUUID() + ".db"
        try {
            withDatabase(name) { database ->
                val dao = database.aiModelDao()
                dao.upsert(model("owned"))
                assertEquals(1, dao.updateDownload("owned", null, DownloadState.NOT_DOWNLOADED,
                    DownloadState.QUEUED, "first", 11L, null, null, null))
                assertEquals(1, dao.updateDownload("owned", "first", DownloadState.QUEUED,
                    DownloadState.DOWNLOADING, "second", 12L, 5_000_000_000L, null, null))
                assertEquals(0, dao.updateDownload("owned", "first", DownloadState.QUEUED,
                    DownloadState.DOWNLOADED, "first", 11L, 9, "/old", null))
                assertEquals("Test model", dao.get("owned")!!.name)
            }
            withDatabase(name) { database ->
                val row = database.aiModelDao().get("owned")!!
                assertEquals(12L, row.downloadId)
                assertEquals(5_000_000_000L, row.totalBytes)
                assertNull(row.localPath)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun catalogFlowEmitsWhenRowsAreInsertedAndDeleted() = runTest {
        val name = "observe-${UUID.randomUUID()}.db"
        try {
            withDatabase(name) { database ->
                val dao = database.aiModelDao()
                val emissions = Channel<List<AiModelEntity>>(Channel.BUFFERED)
                val collector = backgroundScope.launch {
                    dao.getAll().collect { emissions.send(it) }
                }
                try {
                    assertEquals(emptyList<AiModelEntity>(), emissions.receive())
                    val added = model("live-model")
                    dao.upsert(added)
                    assertEquals(listOf(added), emissions.receive())
                    dao.delete(added.id)
                    assertEquals(emptyList<AiModelEntity>(), emissions.receive())
                } finally {
                    collector.cancelAndJoin()
                    emissions.close()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun missingMigrationsRecreateAllTablesOnDowngrade() = runTest {
        val name = "migration-${UUID.randomUUID()}.db"
        try {
            withDatabase(name) { it.aiModelDao().upsert(model("legacy")) }
            BundledSQLiteDriver().open(context.getDatabasePath(name).absolutePath).use {
                it.execSQL("CREATE TABLE obsolete_cache (id INTEGER PRIMARY KEY)")
                it.execSQL("PRAGMA user_version = 3")
            }
            withDatabase(name) { database ->
                assertNull(database.aiModelDao().get("legacy"))
                database.aiModelDao().upsert(model("new"))
                assertEquals(model("new"), database.aiModelDao().get("new"))
            }
            BundledSQLiteDriver().open(context.getDatabasePath(name).absolutePath).use {
                it.prepare("SELECT name FROM sqlite_master WHERE name = 'obsolete_cache'").use { statement ->
                    assertFalse(statement.step())
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun catalogIsAvailableOnFirstQueryAndNotReseededOnReopen() = runTest {
        val name = "seed-${UUID.randomUUID()}.db"
        try {
            withDatabase(name, seed = true) { database ->
                val dao = database.aiModelDao()
                val qwen = checkNotNull(dao.get("qwen3-0.6b"))
                assertEquals("Qwen 3 0.6B", qwen.name)
                assertEquals(600_000_000L, qwen.parameterCount)
                assertEquals(DownloadState.NOT_DOWNLOADED, qwen.downloadState)
                assertNull(qwen.localPath)
                val gemma = checkNotNull(dao.get("gemma-4-e4b-it"))
                assertEquals(3_654_467_584L, gemma.sizeBytes)
                assertNull(gemma.quantization)
                assertEquals(true, "audio" in gemma.capabilities)
                dao.upsert(qwen.copy(name = "Locally updated"))
                dao.delete("gemma-4-e4b-it")
            }
            withDatabase(name, seed = true) { database ->
                assertEquals("Locally updated", database.aiModelDao().get("qwen3-0.6b")?.name)
                assertNull(database.aiModelDao().get("gemma-4-e4b-it"))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun applicationProvidesOneDatabaseAndAiModelDao() {
        val component = AndroidApplicationComponent.from(context)
        assertSame(component.database, component.database)
        assertSame(component.aiModelDao, component.aiModelDao)
        assertSame(component.database.aiModelDao(), component.aiModelDao)
    }

    private fun model(id: String) = AiModelEntity(
        id = id,
        name = "Test model",
        publisher = "Test publisher",
        description = "A model for testing",
        parameterCount = 4_000_000_000L,
        variant = "it",
        quantization = "int4",
        sizeBytes = 3_000_000_000L,
        contextLength = 32768,
        license = "Apache-2.0",
        capabilities = listOf("text", "image,vision", "日本語"),
        supportedBackends = listOf("cpu", "gpu"),
        minLiteRtLmVersion = "0.20.1",
        requiresAuthentication = true,
        downloadUrl = "https://example.com/model.litertlm",
    )

    private suspend fun withDatabase(
        name: String,
        seed: Boolean = false,
        block: suspend (ScopAiDatabase) -> Unit,
    ) {
        val database = createScopAiDatabase(
            Room.databaseBuilder(context, ScopAiDatabase::class.java, name).apply {
                if (seed) addCallback(AiModelDatabaseCallback(AssetModelDataSource(context, AppDispatchers(), Json)))
            },
            Dispatchers.IO,
        )
        try {
            block(database)
        } finally {
            database.close()
        }
    }
}
