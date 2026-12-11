package dev.nesyou.scopai.data.models.downloads

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDownloadProgressObserverTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun pollsAllActiveRequestsTogetherAndKeepsProgressInMemory() = runTest {
        val modelDownloadFiles = ModelDownloadFiles(temporary.root)
        val aiModelDao = MemoryDao(listOf(model("one", 1), model("two", 2)))
        val downloadManagerClient = FakeClient(mutableListOf(
            request(modelDownloadFiles, "one", 1).copy(bytes = 4_000_000_000, total = 5_000_000_000),
            request(modelDownloadFiles, "two", 2).copy(bytes = 123, total = null),
        ))
        val observer = DefaultDownloadProgressObserver(aiModelDao, downloadManagerClient, modelDownloadFiles,
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        val snapshots = mutableListOf<Map<String, ModelDownload>>()
        val collection = backgroundScope.launch { observer.observe().collect(snapshots::add) }
        runCurrent()
        assertEquals(ModelDownload(DownloadStatus.DOWNLOADING, 4_000_000_000, 5_000_000_000), snapshots.last()["one"])
        assertEquals(ModelDownload(DownloadStatus.DOWNLOADING, 123, null), snapshots.last()["two"])
        assertEquals(0, aiModelDao.updateCount)
        assertEquals(1, downloadManagerClient.queryCount)
        val emissions = snapshots.size
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(emissions, snapshots.size)
        assertEquals(2, downloadManagerClient.queryCount)
        collection.cancel()
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(2, downloadManagerClient.queryCount)
    }

    @Test
    fun completionValidatesAndPromotesTheFileAndPersistsOnlyTerminalState() = runTest {
        val modelDownloadFiles = ModelDownloadFiles(temporary.root)
        val aiModelDao = MemoryDao(listOf(model("one", 1)))
        val systemRequest = request(modelDownloadFiles, "one", 1)
        File(systemRequest.path!!).writeBytes(byteArrayOf(1, 2, 3, 4))
        val downloadManagerClient = FakeClient(mutableListOf(systemRequest.copy(
            status = TransferStatus.SUCCESSFUL, bytes = 4, total = 4,
        )))
        val observer = DefaultDownloadProgressObserver(aiModelDao, downloadManagerClient, modelDownloadFiles,
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        backgroundScope.launch { observer.observe().collect {} }
        runCurrent()
        val saved = aiModelDao.get("one")!!
        assertEquals(DownloadState.DOWNLOADED, saved.downloadState)
        assertEquals(4L, saved.totalBytes)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), File(saved.localPath!!).readBytes())
        assertFalse(File(systemRequest.path).exists())
        assertEquals(1, aiModelDao.updateCount)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, downloadManagerClient.queryCount)
    }

    @Test
    fun failedAndInvalidTransfersBecomeRetryableFailures() = runTest {
        val modelDownloadFiles = ModelDownloadFiles(temporary.root)
        val aiModelDao = MemoryDao(listOf(model("one", 1), model("two", 2)))
        val invalid = request(modelDownloadFiles, "one", 1).copy(status = TransferStatus.SUCCESSFUL)
        File(invalid.path!!).writeText("<html>Access denied</html>")
        val downloadManagerClient = FakeClient(mutableListOf(
            invalid, request(modelDownloadFiles, "two", 2).copy(status = TransferStatus.FAILED, failure = DownloadFailure.HTTP),
        ))
        val observer = DefaultDownloadProgressObserver(aiModelDao, downloadManagerClient, modelDownloadFiles,
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        backgroundScope.launch { observer.observe().collect {} }
        runCurrent()
        assertEquals(DownloadFailure.INVALID_FILE, aiModelDao.get("one")!!.downloadFailure)
        assertEquals(DownloadState.FAILED, aiModelDao.get("one")!!.downloadState)
        assertEquals(DownloadFailure.HTTP, aiModelDao.get("two")!!.downloadFailure)
        assertNull(aiModelDao.get("one")!!.localPath)
    }

    @Test
    fun queryErrorsAreRetriedAndAReplacedAttemptCannotReceiveOldProgress() = runTest {
        val modelDownloadFiles = ModelDownloadFiles(temporary.root)
        val aiModelDao = MemoryDao(listOf(model("one", 1)))
        val downloadManagerClient = FakeClient(mutableListOf(request(modelDownloadFiles, "one", 1))).apply {
            failQuery = true
        }
        val observer = DefaultDownloadProgressObserver(aiModelDao, downloadManagerClient, modelDownloadFiles,
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        val snapshots = mutableListOf<Map<String, ModelDownload>>()
        backgroundScope.launch { observer.observe().collect(snapshots::add) }
        runCurrent()
        assertEquals(0, aiModelDao.updateCount)
        downloadManagerClient.failQuery = false
        downloadManagerClient.onQuery = {
            aiModelDao.rows.value = listOf(model("one", 2).copy(downloadToken = "new"))
            downloadManagerClient.systemDownloads += SystemDownload(2, "https://example.com/one", null, TransferStatus.RUNNING, 7, 10)
            modelDownloadFiles.claim("one", "new")
        }
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals("new", aiModelDao.get("one")!!.downloadToken)
        assertEquals(7L, snapshots.last()["one"]?.bytesDownloaded)
        assertEquals(0, aiModelDao.updateCount)
    }

    @Test
    fun unavailableStorageBecomesARecoverableFailure() = runTest {
        val aiModelDao = MemoryDao(listOf(model("one", 1)))
        val downloadManagerClient = FakeClient(mutableListOf(
            SystemDownload(1, "https://example.com/one", "/previous/storage/one.litertlm", TransferStatus.RUNNING),
        ))
        val observer = DefaultDownloadProgressObserver(aiModelDao, downloadManagerClient, ModelDownloadFiles(null),
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        backgroundScope.launch { observer.observe().collect {} }
        runCurrent()
        assertEquals(DownloadState.FAILED, aiModelDao.get("one")!!.downloadState)
        assertEquals(DownloadFailure.STORAGE_UNAVAILABLE, aiModelDao.get("one")!!.downloadFailure)
    }

    @Test
    fun cancellationWinsWhenItRacesWithATerminalWrite() = runTest {
        val modelDownloadFiles = ModelDownloadFiles(temporary.root)
        val aiModelDao = MemoryDao(listOf(model("one", 1)))
        val downloadManagerClient = FakeClient(mutableListOf(
            request(modelDownloadFiles, "one", 1).copy(status = TransferStatus.FAILED, failure = DownloadFailure.HTTP),
        ))
        aiModelDao.onUpdate = {
            aiModelDao.rows.value = listOf(model("one", 1).copy(downloadState = DownloadState.CANCELING))
        }
        val observer = DefaultDownloadProgressObserver(aiModelDao, downloadManagerClient, modelDownloadFiles,
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        val snapshots = mutableListOf<Map<String, ModelDownload>>()
        backgroundScope.launch { observer.observe().collect(snapshots::add) }
        runCurrent()
        assertEquals(DownloadState.CANCELING, aiModelDao.get("one")!!.downloadState)
        assertEquals(0, aiModelDao.updateCount)
        assertTrue(snapshots.none { it["one"]?.status == DownloadStatus.FAILED })
    }

    private fun request(modelDownloadFiles: ModelDownloadFiles, modelId: String, requestId: Long): SystemDownload {
        modelDownloadFiles.prepare()
        modelDownloadFiles.claim(modelId, modelId)
        return SystemDownload(requestId, "https://example.com/$modelId",
            modelDownloadFiles.destination(modelId, modelId).absolutePath, TransferStatus.RUNNING)
    }

    private fun model(modelId: String, requestId: Long) = AiModelEntity(
        id = modelId, name = modelId, publisher = "Test", description = "Test",
        parameterCount = 1, variant = "test", quantization = null, sizeBytes = 1,
        contextLength = null, license = "test", capabilities = emptyList(), supportedBackends = emptyList(),
        minLiteRtLmVersion = null, requiresAuthentication = false, downloadUrl = "https://example.com/$modelId",
        downloadState = DownloadState.QUEUED, downloadId = requestId, downloadToken = modelId,
    )

    private class FakeClient(val systemDownloads: MutableList<SystemDownload>) : DownloadManagerClient {
        var queryCount = 0
        var failQuery = false
        var onQuery: (() -> Unit)? = null
        override fun query(): List<SystemDownload> {
            queryCount++
            if (failQuery) throw IOException("Unavailable")
            onQuery?.also { onQuery = null }?.invoke()
            return systemDownloads.toList()
        }
        override fun enqueue(url: String, title: String, destination: File): Long = error("Not used")
        override fun remove(id: Long) = error("Not used")
    }

    private class MemoryDao(models: List<AiModelEntity>) : AiModelDao {
        val rows = MutableStateFlow(models)
        var updateCount = 0
        var onUpdate: (() -> Unit)? = null
        override fun getAll() = rows
        override suspend fun get(id: String) = rows.value.firstOrNull { it.id == id }
        override suspend fun getDownloads() = rows.value.filter { it.downloadState != DownloadState.NOT_DOWNLOADED }
        override suspend fun upsert(model: AiModelEntity) { rows.value = rows.value.filterNot { it.id == model.id } + model }
        override suspend fun delete(id: String) { rows.value = rows.value.filterNot { it.id == id } }
        override suspend fun updateDownload(
            id: String, expectedToken: String?, expectedState: DownloadState, state: DownloadState,
            token: String?, requestId: Long?, total: Long?, localPath: String?, failure: DownloadFailure?,
        ): Int {
            onUpdate?.also { onUpdate = null }?.invoke()
            val previous = get(id) ?: return 0
            if (previous.downloadToken != expectedToken || previous.downloadState != expectedState) return 0
            updateCount++
            upsert(previous.copy(downloadState = state, downloadToken = token, downloadId = requestId,
                totalBytes = total, localPath = localPath, downloadFailure = failure))
            return 1
        }
    }
}
