package dev.nesyou.scopai.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ChatMigrationTest {
    @Test
    fun versionOneUpgradeRetainsDownloadedModelData() = runTest {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "upgrade-" + UUID.randomUUID() + ".db"
        try {
            val schema = instrumentation.context.assets.open(
                "dev.nesyou.scopai.database.ScopAiDatabase/1.json"
            ).bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject }
                .getValue("database").jsonObject
            context.getDatabasePath(name).parentFile!!.mkdirs()
            BundledSQLiteDriver().open(context.getDatabasePath(name).absolutePath).use { connection ->
                schema.getValue("entities").jsonArray.forEach { element ->
                    val entity = element.jsonObject
                    connection.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace(
                        "\${TABLE_NAME}", entity.getValue("tableName").jsonPrimitive.content
                    ))
                }
                schema.getValue("setupQueries").jsonArray.forEach {
                    connection.execSQL(it.jsonPrimitive.content)
                }
                connection.execSQL("""
                    INSERT INTO ai_models (
                        id, name, publisher, description, parameter_count, variant, size_bytes,
                        license, capabilities, supported_backends, requires_authentication, download_url,
                        download_state, local_path, download_token
                    ) VALUES (
                        'saved', 'Saved model', 'Publisher', 'Description', 600000000, 'it', 1000,
                        'Apache-2.0', '[]', '[]', 0, 'https://example.com/model',
                        'DOWNLOADED', '/models/saved.litertlm', 'attempt'
                    )
                """.trimIndent())
                connection.execSQL("PRAGMA user_version = 1")
            }
            val database = createScopAiDatabase(
                Room.databaseBuilder(context, ScopAiDatabase::class.java, name), Dispatchers.IO
            )
            try {
                val model = database.aiModelDao().get("saved")
                assertNotNull(model)
                assertEquals("/models/saved.litertlm", model!!.localPath)
                assertEquals("attempt", model.downloadToken)
                assertEquals("Saved model", model.name)
                BundledSQLiteDriver().open(context.getDatabasePath(name).absolutePath).use { connection ->
                    connection.prepare("SELECT COUNT(*) FROM conversations").use {
                        it.step()
                        assertEquals(0L, it.getLong(0))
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
