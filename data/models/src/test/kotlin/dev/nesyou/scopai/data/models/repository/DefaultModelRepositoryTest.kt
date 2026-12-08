package dev.nesyou.scopai.data.models.repository

import android.content.Context
import android.content.res.AssetManager
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.Mockito.mock
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.CoroutineContext
import org.mockito.Mockito.`when` as whenever

class DefaultModelRepositoryTest {
    private val appDispatchers = AppDispatchers()

    @Test
    fun readsBundledCatalogAsDomainModels() = runTest {
        val repository = DefaultModelRepository(
            dataSource(
                openCatalog = { checkNotNull(javaClass.getResourceAsStream("/models.json")) },
                appDispatchers = appDispatchers,
            ),
        )

        val models = repository.getModels()

        assertTrue(models.isNotEmpty())
        val qwen = models.first { it.id == "qwen3-0.6b" }
        assertEquals("Qwen 3 0.6B", qwen.name)
        assertEquals("Qwen", qwen.publisher)
        assertEquals(600_000_000L, qwen.parameterCount)
        assertEquals("hybrid", qwen.variant)
        assertEquals("0.19.0", qwen.minLiteRtLmVersion)
        assertFalse(qwen.requiresAuthentication)

        val gemma = models.first { it.id == "gemma-4-e4b-it" }
        assertEquals(8_000_000_000L, gemma.parameterCount)
        assertEquals(3_654_467_584L, gemma.sizeBytes)
        assertNull(gemma.quantization)
        assertNull(gemma.minLiteRtLmVersion)
        assertTrue("audio" in gemma.capabilities)

        val lightweightGemma = models.first { it.id == "gemma-3-270m-it" }
        assertNull(lightweightGemma.contextLength)
        assertTrue(lightweightGemma.requiresAuthentication)
    }

    @Test
    fun acceptsEmptyCatalog() = runTest {
        assertTrue(repository("""{"schemaVersion":1,"models":[]}""").getModels().isEmpty())
    }

    @Test
    fun readsCatalogOnInjectedIoDispatcher() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        var dispatched = false
        val ioDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched = true
                testDispatcher.dispatch(context, block)
            }
        }
        val repository = DefaultModelRepository(
            dataSource(
                openCatalog = { """{"schemaVersion":1,"models":[]}""".byteInputStream() },
                appDispatchers = AppDispatchers(io = ioDispatcher),
            ),
        )

        repository.getModels()

        assertTrue("Catalog read must use the injected I/O dispatcher", dispatched)
    }

    @Test
    fun closesCatalogStreamAfterReading() = runTest {
        val stream = TrackingInputStream("""{"schemaVersion":1,"models":[]}""")
        DefaultModelRepository(
            dataSource(openCatalog = { stream }, appDispatchers = appDispatchers),
        ).getModels()
        assertTrue(stream.closed)
    }

    @Test
    fun propagatesMalformedJsonAndClosesStream() = runTest {
        val stream = TrackingInputStream("invalid json")
        try {
            DefaultModelRepository(
                dataSource(openCatalog = { stream }, appDispatchers = appDispatchers),
            ).getModels()
            fail("Expected malformed catalog to fail")
        } catch (_: SerializationException) {
            assertTrue(stream.closed)
        }
    }

    @Test
    fun propagatesAssetReadFailure() = runTest {
        val repository = DefaultModelRepository(
            dataSource(
                openCatalog = { throw IOException("Asset unavailable") },
                appDispatchers = appDispatchers,
            ),
        )
        try {
            repository.getModels()
            fail("Expected asset read failure")
        } catch (error: IOException) {
            assertEquals("Asset unavailable", error.message)
        }
    }

    @Test
    fun opensCatalogOnlyWhenModelsAreRequested() = runTest {
        var opens = 0
        val repository = DefaultModelRepository(
            dataSource(openCatalog = {
                opens++
                """{"schemaVersion":1,"models":[]}""".byteInputStream()
            }),
        )

        assertEquals(0, opens)
        repository.getModels()
        assertEquals(1, opens)
    }

    @Test
    fun usesInjectedJsonConfiguration() = runTest {
        val catalog = """
            {
                "schemaVersion": 1,
                "extraCatalogField": true,
                "models": [{
                    "id": "test-model",
                    "name": "Test model",
                    "publisher": "Test publisher",
                    "description": "Model for mapping tests",
                    "parameterCount": 4500000000,
                    "variant": "instruct",
                    "quantization": "int4",
                    "sizeBytes": 3500000000,
                    "contextLength": 4096,
                    "license": "Apache-2.0",
                    "capabilities": ["text-generation", "reasoning"],
                    "supportedBackends": ["cpu", "gpu"],
                    "minLiteRtLmVersion": "0.20.0",
                    "requiresAuthentication": true,
                    "downloadUrl": "https://example.com/test-model.litertlm",
                    "extraModelField": true
                }]
            }
        """.trimIndent()
        val repository = DefaultModelRepository(
            dataSource(
                openCatalog = { catalog.byteInputStream() },
                json = Json { ignoreUnknownKeys = true },
            ),
        )

        assertEquals(
            AiModel(
                id = "test-model",
                name = "Test model",
                publisher = "Test publisher",
                description = "Model for mapping tests",
                parameterCount = 4_500_000_000L,
                variant = "instruct",
                quantization = "int4",
                sizeBytes = 3_500_000_000L,
                contextLength = 4096,
                license = "Apache-2.0",
                capabilities = ImmutableList("text-generation", "reasoning"),
                supportedBackends = ImmutableList("cpu", "gpu"),
                minLiteRtLmVersion = "0.20.0",
                requiresAuthentication = true,
                downloadUrl = "https://example.com/test-model.litertlm",
            ),
            repository.getModels().single(),
        )
    }

    private fun dataSource(
        openCatalog: () -> InputStream,
        appDispatchers: AppDispatchers = this.appDispatchers,
        json: Json = Json,
    ): AssetModelDataSource {
        val context = mock(Context::class.java)
        val assets = mock(AssetManager::class.java)
        whenever(context.assets).thenReturn(assets)
        whenever(assets.open("models.json")).thenAnswer { openCatalog() }
        return AssetModelDataSource(context = context, appDispatchers = appDispatchers, json = json)
    }

    private fun repository(json: String): DefaultModelRepository =
        DefaultModelRepository(
            dataSource(
                openCatalog = { json.byteInputStream() },
                appDispatchers = appDispatchers,
            ),
        )

    private class TrackingInputStream(content: String) : ByteArrayInputStream(content.toByteArray()) {
        var closed = false
            private set

        override fun close() {
            closed = true
            super.close()
        }
    }
}
