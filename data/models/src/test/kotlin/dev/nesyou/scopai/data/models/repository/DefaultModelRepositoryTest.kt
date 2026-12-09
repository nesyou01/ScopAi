package dev.nesyou.scopai.data.models.repository

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultModelRepositoryTest {
    @Test
    fun readsLocalChangesAndMapsAllCatalogFields() = runTest {
        val entity = model()
        val dao = FakeDao(listOf(entity))
        val repository = DefaultModelRepository(dao, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)))
        val result = repository.getModels().first().single()
        assertEquals(entity.id, result.id)
        assertEquals(entity.name, result.name)
        assertEquals(entity.publisher, result.publisher)
        assertEquals(entity.description, result.description)
        assertEquals(entity.parameterCount, result.parameterCount)
        assertEquals(entity.variant, result.variant)
        assertEquals(entity.quantization, result.quantization)
        assertEquals(entity.sizeBytes, result.sizeBytes)
        assertEquals(entity.contextLength, result.contextLength)
        assertEquals(entity.license, result.license)
        assertEquals(entity.capabilities, result.capabilities)
        assertEquals(entity.supportedBackends, result.supportedBackends)
        assertEquals(entity.minLiteRtLmVersion, result.minLiteRtLmVersion)
        assertEquals(entity.requiresAuthentication, result.requiresAuthentication)
        assertEquals(entity.downloadUrl, result.downloadUrl)

        dao.models = listOf(entity.copy(name = "Locally edited", quantization = null, contextLength = null, minLiteRtLmVersion = null))
        val updated = repository.getModels().first().single()
        assertEquals("Locally edited", updated.name)
        assertNull(updated.quantization)
        assertNull(updated.contextLength)
        assertNull(updated.minLiteRtLmVersion)
    }

    @Test
    fun returnsEmptyDatabaseWithoutAssetFallback() = runTest {
        assertTrue(DefaultModelRepository(FakeDao(emptyList()), AppDispatchers(io = UnconfinedTestDispatcher(testScheduler))).getModels().first().isEmpty())
    }

    @Test
    fun propagatesDatabaseFailure() = runTest {
        val error = IllegalStateException("Database unavailable")
        val dao = FakeDao(emptyList(), error)
        try {
            DefaultModelRepository(dao, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler))).getModels().first()
            fail("Expected database failure")
        } catch (actual: IllegalStateException) {
            assertEquals(error.message, actual.message)
        }
    }

    @Test
    fun emitsDatabaseChangesToAnExistingCollector() = runTest {
        val dao = FakeDao(listOf(model()))
        val repository = DefaultModelRepository(dao, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)))
        val emissions = async(UnconfinedTestDispatcher(testScheduler)) {
            repository.getModels().take(2).toList()
        }

        dao.models = listOf(model().copy(name = "Changed while collecting"))

        assertEquals(listOf("Local model", "Changed while collecting"), emissions.await().map { it.single().name })
    }

    private fun model() = AiModelEntity(
        id = "local-model", name = "Local model", publisher = "Publisher",
        description = "A local catalog entry", parameterCount = 600_000_000L,
        variant = "instruct", quantization = "int4", sizeBytes = 500_000_000L,
        contextLength = 4096, license = "Apache-2.0", capabilities = listOf("text"),
        supportedBackends = listOf("cpu", "gpu"), minLiteRtLmVersion = "0.19.0",
        requiresAuthentication = true, downloadUrl = "https://example.com/model.litertlm",
    )

    private class FakeDao(
        models: List<AiModelEntity>,
        private val failure: Exception? = null,
    ) : AiModelDao {
        private val state = MutableStateFlow(models)
        var models: List<AiModelEntity>
            get() = state.value
            set(value) { state.value = value }

        override fun getAll(): Flow<List<AiModelEntity>> = flow {
            failure?.let { throw it }
            emitAll(state)
        }
        override suspend fun get(id: String) = models.firstOrNull { it.id == id }
        override suspend fun upsert(model: AiModelEntity) = error("Unused")
        override suspend fun delete(id: String) = error("Unused")
    }
}
