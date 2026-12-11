package dev.nesyou.scopai.data.models.downloads

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DefaultModelDownloadsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun publicModelsEnqueueOnlyOnce() = runTest {
        val dao = MemoryDao(model())
        val client = FakeClient()
        val files = ModelDownloadFiles(temporary.root)
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        listOf(async { manager.download("model") }, async { manager.download("model") }).awaitAll()
        assertEquals(1, client.rows.size)
        val queued = dao.get("model")!!
        assertEquals(DownloadState.QUEUED, queued.downloadState)
        assertNotNull(queued.downloadToken)
        assertNotNull(queued.downloadId)
        assertNull(queued.localPath)
        assertNull(dao.get("model")!!.totalBytes)
    }

    @Test
    fun cancelThenStartUsesAFreshAttemptAndRemovesThePartialFile() = runTest {
        val dao = MemoryDao(model())
        val client = FakeClient()
        val files = ModelDownloadFiles(temporary.root)
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.download("model")
        val old = client.rows.single()
        File(old.path!!).writeBytes(byteArrayOf(1))
        manager.cancel("model")
        assertEquals(DownloadState.NOT_DOWNLOADED, dao.get("model")!!.downloadState)
        assertFalse(File(old.path).exists())
        manager.download("model")
        val current = client.rows.single()
        assertNotEquals(old.id, current.id)
        assertNotEquals(old.path, current.path)
        assertEquals(current.id, dao.get("model")!!.downloadId)
        assertEquals(DownloadState.QUEUED, dao.get("model")!!.downloadState)
        assertNull(dao.get("model")!!.localPath)
    }

    @Test
    fun restoredRequestIdCannotCancelAnUnrelatedDownload() = runTest {
        val files = ModelDownloadFiles(temporary.root)
        val dao = MemoryDao(model().copy(downloadState = DownloadState.DOWNLOADING, downloadToken = "restored", downloadId = 91))
        val client = FakeClient().apply {
            rows += SystemDownload(91, "https://example.com/other", "/other/file", TransferStatus.RUNNING)
        }
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.cancel("model")
        assertEquals(1, client.rows.size)
        assertEquals(DownloadState.NOT_DOWNLOADED, dao.get("model")!!.downloadState)
    }

    @Test
    fun failedCleanupCanBeRetriedByCancelingAgain() = runTest {
        val dao = MemoryDao(model())
        val client = FakeClient()
        val files = ModelDownloadFiles(temporary.root)
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.download("model")
        client.failRemoval = true
        manager.cancel("model")
        assertEquals(DownloadState.CANCELING, dao.get("model")!!.downloadState)
        assertEquals(DownloadFailure.CLEANUP_FAILED, dao.get("model")!!.downloadFailure)
        manager.retry("model")
        assertEquals(1, client.rows.size)
        client.failRemoval = false
        manager.cancel("model")
        assertEquals(DownloadState.NOT_DOWNLOADED, dao.get("model")!!.downloadState)
        assertTrue(client.rows.isEmpty())
    }

    @Test
    fun enqueueFailureIsPersistedAndRetryable() = runTest {
        val dao = MemoryDao(model())
        val client = FakeClient().apply { failEnqueue = true }
        val files = ModelDownloadFiles(temporary.root)
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.download("model")
        assertEquals(DownloadFailure.CANNOT_START, dao.get("model")!!.downloadFailure)
        client.failEnqueue = false
        manager.retry("model")
        assertEquals(1, client.rows.size)
        assertEquals(DownloadState.QUEUED, dao.get("model")!!.downloadState)
        assertNull(dao.get("model")!!.downloadFailure)
    }

    @Test
    fun restoredRequestWithoutADestinationWaitsUntilOwnershipCanBeVerified() = runTest {
        val files = ModelDownloadFiles(temporary.root)
        val row = model().copy(downloadState = DownloadState.QUEUED, downloadToken = "restored", downloadId = 91)
        val dao = MemoryDao(row)
        val client = FakeClient()
        val request = SystemDownload(91, row.downloadUrl, files.destination(row.id, "restored").absolutePath, TransferStatus.PENDING)
        client.rows += request.copy(path = null)
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        assertEquals(DownloadState.QUEUED, dao.get("model")!!.downloadState)
        manager.cancel("model")
        assertEquals(DownloadState.CANCELING, dao.get("model")!!.downloadState)
        assertEquals(1, client.rows.size)
        client.rows[0] = request
        manager.cancel("model")
        assertEquals(DownloadState.NOT_DOWNLOADED, dao.get("model")!!.downloadState)
        assertTrue(client.rows.isEmpty())
    }

    @Test
    fun cancelWorksBeforeTheSystemPublishesADestinationForAnOwnedRequest() = runTest {
        val dao = MemoryDao(model())
        val client = FakeClient()
        val files = ModelDownloadFiles(temporary.root)
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.download("model")
        client.rows[0] = client.rows.single().copy(path = null)
        manager.cancel("model")
        assertTrue(client.rows.isEmpty())
        assertEquals(DownloadState.NOT_DOWNLOADED, dao.get("model")!!.downloadState)
    }

    @Test
    fun deletingADownloadedModelRemovesFilesAndResetsOnlyDownloadFields() = runTest {
        val files = ModelDownloadFiles(temporary.root)
        val readyFile = files.completedDestination("model", "ready")
        readyFile.writeBytes(byteArrayOf(1, 2, 3))
        files.claim("model", "ready")
        val downloaded = model().copy(
            downloadState = DownloadState.DOWNLOADED, downloadToken = "ready", downloadId = 7,
            totalBytes = 3, localPath = readyFile.absolutePath,
        )
        val dao = MemoryDao(downloaded)
        val client = FakeClient().apply {
            rows += SystemDownload(7, downloaded.downloadUrl, files.destination("model", "ready").absolutePath, TransferStatus.SUCCESSFUL)
        }
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.delete("model")
        assertEquals(model(), dao.get("model"))
        assertFalse(readyFile.exists())
        assertFalse(files.hasClaim("model", "ready"))
        assertTrue(client.rows.isEmpty())
    }

    @Test
    fun failedDeletionKeepsARetryableCleanupStateAndTheFile() = runTest {
        val files = ModelDownloadFiles(temporary.root)
        val readyFile = files.completedDestination("model", "ready")
        readyFile.writeBytes(byteArrayOf(1, 2, 3))
        val downloaded = model().copy(
            downloadState = DownloadState.DOWNLOADED, downloadToken = "ready", downloadId = 7,
            localPath = readyFile.absolutePath,
        )
        val dao = MemoryDao(downloaded)
        val client = FakeClient().apply {
            rows += SystemDownload(7, downloaded.downloadUrl, files.destination("model", "ready").absolutePath, TransferStatus.SUCCESSFUL)
            failRemoval = true
        }
        val manager = DefaultModelDownloads(dao, client, files, AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.delete("model")
        assertEquals(DownloadState.CANCELING, dao.get("model")!!.downloadState)
        assertEquals(DownloadFailure.CLEANUP_FAILED, dao.get("model")!!.downloadFailure)
        assertTrue(readyFile.exists())
        client.failRemoval = false
        manager.cancel("model")
        assertEquals(model(), dao.get("model"))
        assertFalse(readyFile.exists())
    }

    @Test
    fun deleteDoesNotCancelAnActiveDownload() = runTest {
        val dao = MemoryDao(model())
        val client = FakeClient()
        val manager = DefaultModelDownloads(dao, client, ModelDownloadFiles(temporary.root),
            AppDispatchers(io = StandardTestDispatcher(testScheduler)))
        manager.download("model")
        val queued = dao.get("model")
        manager.delete("model")
        assertEquals(queued, dao.get("model"))
        assertEquals(1, client.rows.size)
    }

    private fun model() = AiModelEntity(
        id = "model", name = "Public model", publisher = "Test", description = "Test",
        parameterCount = 1, variant = "test", quantization = null, sizeBytes = 3_000_000_000,
        contextLength = null, license = "test", capabilities = emptyList(),
        supportedBackends = emptyList(), minLiteRtLmVersion = null,
        requiresAuthentication = true, downloadUrl = "https://example.com/model.litertlm",
    )

    private class FakeClient : DownloadManagerClient {
        val rows = mutableListOf<SystemDownload>()
        var failEnqueue = false
        var failRemoval = false
        private var nextId = 1L
        override fun enqueue(url: String, title: String, destination: File): Long {
            if (failEnqueue) throw IOException("Enqueue unavailable")
            val id = nextId++
            rows += SystemDownload(id, url, destination.absolutePath, TransferStatus.PENDING)
            return id
        }
        override fun query() = rows.toList()
        override fun remove(id: Long) {
            if (failRemoval) throw IOException("Remove unavailable")
            rows.firstOrNull { it.id == id }?.path?.let { File(it).delete() }
            rows.removeAll { it.id == id }
        }
    }

    private class MemoryDao(model: AiModelEntity) : AiModelDao {
        private val rows = MutableStateFlow(listOf(model))
        override fun getAll() = rows
        override suspend fun get(id: String) = rows.value.firstOrNull { it.id == id }
        override suspend fun getDownloads() = rows.value.filter { it.downloadState != DownloadState.NOT_DOWNLOADED }
        override suspend fun upsert(model: AiModelEntity) { rows.value = rows.value.filterNot { it.id == model.id } + model }
        override suspend fun delete(id: String) { rows.value = rows.value.filterNot { it.id == id } }
        override suspend fun updateDownload(
            id: String, expectedToken: String?, expectedState: DownloadState, state: DownloadState,
            token: String?, requestId: Long?, total: Long?, localPath: String?, failure: DownloadFailure?,
        ): Int {
            val old = get(id) ?: return 0
            if (old.downloadToken != expectedToken || old.downloadState != expectedState) return 0
            upsert(old.copy(downloadState = state, downloadToken = token, downloadId = requestId,
                totalBytes = total, localPath = localPath, downloadFailure = failure))
            return 1
        }
    }
}
