package dev.nesyou.scopai.data.models.repository

import androidx.datastore.core.DataStore
import androidx.datastore.core.okio.OkioStorage
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.ModelSettingsDataSource
import dev.nesyou.scopai.data.models.local.ModelSettingsSerializer
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.aimodels.repository.DownloadProgressObserver
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultModelRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()
    private val storeJobs = mutableListOf<Job>()

    @After
    fun closeStores() = runBlocking {
        storeJobs.forEach { it.cancelAndJoin() }
    }

    @Test
    fun readsLocalChangesAndMapsAllCatalogFields() = runTest {
        val entity = model()
        val dao = FakeDao(listOf(entity))
        val repository = DefaultModelRepository(dao, emptyProgressObserver, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)), newSettingsDataSource())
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
    fun mapsDownloadStateAndLargeTotalLength() = runTest {
        val entity = model().copy(
            downloadState = DownloadState.DOWNLOADING,
            totalBytes = 5_000_000_000L,
        )
        val repository = DefaultModelRepository(
            FakeDao(listOf(entity)),
            emptyProgressObserver,
            AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)),
            newSettingsDataSource(),
        )
        val download = repository.getModels().first().single().download
        assertEquals(DownloadStatus.DOWNLOADING, download.status)
        assertEquals(5_000_000_000L, download.totalBytes)
        assertNull(download.localPath)
    }

    @Test
    fun returnsEmptyDatabaseWithoutAssetFallback() = runTest {
        assertTrue(DefaultModelRepository(FakeDao(emptyList()), emptyProgressObserver, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)), newSettingsDataSource()).getModels().first().isEmpty())
    }

    @Test
    fun propagatesDatabaseFailure() = runTest {
        val error = IllegalStateException("Database unavailable")
        val dao = FakeDao(emptyList(), error)
        try {
            DefaultModelRepository(dao, emptyProgressObserver, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)), newSettingsDataSource()).getModels().first()
            fail("Expected database failure")
        } catch (actual: IllegalStateException) {
            assertEquals(error.message, actual.message)
        }
    }

    @Test
    fun emitsDatabaseChangesToAnExistingCollector() = runTest {
        val dao = FakeDao(listOf(model()))
        val repository = DefaultModelRepository(dao, emptyProgressObserver, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)), newSettingsDataSource())
        val emissions = async(UnconfinedTestDispatcher(testScheduler)) {
            repository.getModels().take(2).toList()
        }

        runCurrent()
        dao.models = listOf(model().copy(name = "Changed while collecting"))

        assertEquals(listOf("Local model", "Changed while collecting"), emissions.await().map { it.single().name })
    }

    @Test
    fun combinesLiveProgressWithCatalogChangesAndPreservesTerminalAndCancelingStates() = runTest {
        val dao = FakeDao(listOf(model().copy(downloadState = DownloadState.QUEUED)))
        val progress = MutableStateFlow<Map<String, ModelDownload>>(emptyMap())
        val observer = object : DownloadProgressObserver {
            override fun observe() = progress
        }
        val repository = DefaultModelRepository(dao, observer, AppDispatchers(io = UnconfinedTestDispatcher(testScheduler)), newSettingsDataSource())
        val emissions = mutableListOf<ImmutableList<AiModel>>()
        val collection = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.getModels().toList(emissions)
        }
        val snapshot = ModelDownload(DownloadStatus.DOWNLOADING, 4_000_000_000, 5_000_000_000)
        progress.value = mapOf("local-model" to snapshot)
        runCurrent()
        assertEquals(snapshot, emissions.last().single().download)

        dao.models = listOf(dao.models.single().copy(name = "Updated catalog name"))
        runCurrent()
        assertEquals("Updated catalog name", emissions.last().single().name)
        assertEquals(snapshot, emissions.last().single().download)

        for (state in listOf(DownloadState.CANCELING, DownloadState.DOWNLOADED, DownloadState.FAILED, DownloadState.NOT_DOWNLOADED)) {
            dao.models = listOf(dao.models.single().copy(downloadState = state))
            runCurrent()
            assertEquals(DownloadStatus.valueOf(state.name), emissions.last().single().download.status)
        }
        collection.cancelAndJoin()
        assertEquals(0, progress.subscriptionCount.value)
    }

    @Test
    fun selectionIsRestoredAfterReopeningTheSettingsFile() = runTest {
        val file = temporaryFolder.newFolder().resolve("model-settings.json")
        val dao = FakeDao(listOf(model().copy(
            downloadState = DownloadState.DOWNLOADED, localPath = "/models/ready",
        )))
        val repository = DefaultModelRepository(
            dao, emptyProgressObserver, AppDispatchers(), newSettingsDataSource(file),
        )
        assertNull(repository.getSelectedModel().first())
        repository.selectModel("local-model")
        assertEquals("local-model", repository.getSelectedModel().first()?.id)

        storeJobs.last().cancelAndJoin()
        val reopened = DefaultModelRepository(
            dao, emptyProgressObserver, AppDispatchers(), newSettingsDataSource(file),
        )
        assertEquals("local-model", reopened.getSelectedModel().first()?.id)
        assertTrue(!file.readText().contains("/models/ready"))
    }

    @Test
    fun onlyDownloadedModelsWithALocalPathCanReplaceTheSelection() = runTest {
        val dao = FakeDao(listOf(
            model().copy(downloadState = DownloadState.DOWNLOADED, localPath = "/models/ready"),
            model().copy(id = "pending"),
            model().copy(id = "missing-path", downloadState = DownloadState.DOWNLOADED),
        ))
        val repository = DefaultModelRepository(
            dao, emptyProgressObserver, AppDispatchers(), newSettingsDataSource(),
        )
        repository.selectModel("local-model")
        for (id in listOf("pending", "missing-path", "unknown")) {
            repository.selectModel(id)
            assertEquals("local-model", repository.getSelectedModel().first()?.id)
        }
    }

    @Test
    fun selectedModelTracksCatalogChangesAndHidesUnavailableModels() = runTest {
        val dao = FakeDao(listOf(model().copy(
            downloadState = DownloadState.DOWNLOADED, localPath = "/models/ready",
        )))
        val repository = DefaultModelRepository(
            dao, emptyProgressObserver, AppDispatchers(), newSettingsDataSource(),
        )
        repository.selectModel("local-model")
        assertEquals("Local model", repository.getSelectedModel().first()?.name)
        dao.models = listOf(dao.models.single().copy(name = "Renamed"))
        assertEquals("Renamed", repository.getSelectedModel().first()?.name)
        dao.models = listOf(dao.models.single().copy(localPath = null))
        assertNull(repository.getSelectedModel().first())
        dao.models = listOf(dao.models.single().copy(
            downloadState = DownloadState.NOT_DOWNLOADED, localPath = "/models/ready",
        ))
        assertNull(repository.getSelectedModel().first())
        dao.models = emptyList()
        assertNull(repository.getSelectedModel().first())
    }

    @Test
    fun clearingAnotherModelDoesNotEraseTheCurrentSelection() = runTest {
        val dao = FakeDao(listOf(model().copy(
            downloadState = DownloadState.DOWNLOADED, localPath = "/models/ready",
        )))
        val settings = newSettingsDataSource()
        val repository = DefaultModelRepository(dao, emptyProgressObserver, AppDispatchers(), settings)
        repository.selectModel("local-model")
        repository.clearSelectedModel("another-model")
        assertEquals("local-model", settings.data.first().selectedModelId)
        repository.clearSelectedModel("local-model")
        assertNull(settings.data.first().selectedModelId)
        assertNull(repository.getSelectedModel().first())
    }

    private fun newSettingsDataSource(
        file: File = temporaryFolder.newFolder().resolve("model-settings.json"),
    ): ModelSettingsDataSource {
        val job = Job().also(storeJobs::add)
        return DataStore.Builder(
            storage = OkioStorage(
                fileSystem = FileSystem.SYSTEM,
                serializer = ModelSettingsSerializer(Json { ignoreUnknownKeys = true }),
                producePath = { file.toOkioPath() },
            ),
            context = Dispatchers.IO + job,
        ).build()
    }

    private val emptyProgressObserver = object : DownloadProgressObserver {
        override fun observe() = flowOf(emptyMap<String, ModelDownload>())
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
        override suspend fun getDownloads() = models.filter { it.downloadToken != null }
        override suspend fun updateDownload(
            id: String, expectedToken: String?,
            expectedState: dev.nesyou.scopai.data.models.local.entities.DownloadState,
            state: dev.nesyou.scopai.data.models.local.entities.DownloadState,
            token: String?, requestId: Long?, total: Long?, localPath: String?,
            failure: dev.nesyou.scopai.domain.aimodels.model.DownloadFailure?,
        ): Int = error("Unused")
    }
}
