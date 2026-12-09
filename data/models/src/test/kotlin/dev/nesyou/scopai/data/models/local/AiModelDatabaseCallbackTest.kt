package dev.nesyou.scopai.data.models.local

import android.content.Context
import android.content.res.AssetManager
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import java.io.ByteArrayInputStream
import org.mockito.Mockito.`when` as whenever

class AiModelDatabaseCallbackTest {
    @Test
    fun creationWritesCatalogFieldsUsingBoundParameters() {
        val writes = recordWrites(destructive = false)

        assertEquals(1, writes.size)
        assertEquals(
            listOf(
                "test-model", "Test's model", "Publisher", "A model", 4_000_000_000L,
                "it", null, 3_000_000_000L, null, "Apache-2.0",
                """["text","image,vision"]""", """["cpu","gpu"]""", null, 1L,
                "https://example.com/model.litertlm",
            ),
            writes.single(),
        )
    }

    @Test
    fun destructiveMigrationDoesNotInsertBeforeTablesAreRecreated() {
        assertTrue(recordWrites(destructive = true).isEmpty())
    }

    @Test
    fun malformedCatalogClosesStreamAndFailsBeforeInserting() {
        var closed = false
        val stream = object : ByteArrayInputStream("invalid json".toByteArray()) {
            override fun close() {
                closed = true
                super.close()
            }
        }
        val connection = mock(SQLiteConnection::class.java)
        val callback = callback(stream)
        try {
            callback.onCreate(connection)
            throw AssertionError("Expected malformed catalog to fail")
        } catch (_: SerializationException) {
            assertTrue(closed)
            verifyNoInteractions(connection)
        }
    }

    private fun recordWrites(destructive: Boolean): List<List<Any?>> {
        val connection = mock(SQLiteConnection::class.java)
        val statement = mock(SQLiteStatement::class.java)
        val bindings = mutableMapOf<Int, Any?>()
        val writes = mutableListOf<List<Any?>>()
        whenever(connection.prepare(anyString())).thenAnswer { call ->
            val sql = call.getArgument<String>(0)
            assertTrue(sql.contains("INSERT OR IGNORE INTO ai_models"))
            assertTrue(sql.contains("parameter_count"))
            assertTrue(sql.contains("download_url"))
            statement
        }
        doAnswer {
            bindings[it.getArgument(0)] = it.getArgument<String>(1)
            null
        }.`when`(statement).bindText(org.mockito.ArgumentMatchers.anyInt(), anyString())
        doAnswer {
            bindings[it.getArgument(0)] = it.getArgument<Long>(1)
            null
        }.`when`(statement).bindLong(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyLong())
        doAnswer {
            bindings[it.getArgument(0)] = null
            null
        }.`when`(statement).bindNull(org.mockito.ArgumentMatchers.anyInt())
        whenever(statement.step()).thenAnswer {
            writes += (1..15).map { bindings[it] }
            false
        }
        val callback = callback(CATALOG.byteInputStream())
        if (destructive) callback.onDestructiveMigration(connection) else callback.onCreate(connection)
        return writes
    }

    private fun callback(stream: ByteArrayInputStream): AiModelDatabaseCallback {
        val context = mock(Context::class.java)
        val assets = mock(AssetManager::class.java)
        whenever(context.assets).thenReturn(assets)
        whenever(assets.open("models.json")).thenReturn(stream)
        return AiModelDatabaseCallback(AssetModelDataSource(context, AppDispatchers(), Json))
    }

    private companion object {
        val CATALOG = """
            {
              "schemaVersion": 1,
              "models": [{
                "id": "test-model",
                "name": "Test's model",
                "publisher": "Publisher",
                "description": "A model",
                "parameterCount": 4000000000,
                "variant": "it",
                "quantization": null,
                "sizeBytes": 3000000000,
                "contextLength": null,
                "license": "Apache-2.0",
                "capabilities": ["text", "image,vision"],
                "supportedBackends": ["cpu", "gpu"],
                "minLiteRtLmVersion": null,
                "requiresAuthentication": true,
                "downloadUrl": "https://example.com/model.litertlm"
              }]
            }
        """.trimIndent()
    }
}
