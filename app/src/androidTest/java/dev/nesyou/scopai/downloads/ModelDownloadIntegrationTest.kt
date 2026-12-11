package dev.nesyou.scopai.downloads

import android.app.DownloadManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.MainActivity
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.downloads.AndroidDownloadManagerClient
import dev.nesyou.scopai.data.models.downloads.DefaultDownloadProgressObserver
import dev.nesyou.scopai.data.models.downloads.DefaultModelDownloads
import dev.nesyou.scopai.data.models.downloads.ModelDownloadFiles
import dev.nesyou.scopai.data.models.downloads.SystemDownload
import dev.nesyou.scopai.data.models.downloads.TransferStatus
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import dev.nesyou.scopai.di.AndroidApplicationComponent
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class ModelDownloadIntegrationTest {
    @Test
    fun systemTransferExposesLiveProgressAndPersistsCompletion() = runBlocking {
        transfer(useApplicationComponent = false)
    }

    @Test
    fun activeDownloadSurvivesActivityRecreationWithoutAnotherRequest() = runBlocking {
        transfer(useApplicationComponent = true, recreateActivity = true)
    }

    private suspend fun transfer(useApplicationComponent: Boolean, recreateActivity: Boolean = false) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val service = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val adapter = AndroidDownloadManagerClient(service)
        val modelId = "download-fixture-" + UUID.randomUUID()
        val root = File(context.getExternalFilesDir(null),
            if (useApplicationComponent) "models" else "models/" + modelId)
        val server = ServerSocket(0)
        val executor = Executors.newSingleThreadExecutor()
        val payload = ByteArray(512 * 1024) { (it % 251).toByte() }
        val bodyStarted = CountDownLatch(1)
        val finishTransfer = CountDownLatch(1)
        val response = executor.submit {
            server.accept().use { socket ->
                socket.soTimeout = 10_000
                val reader = socket.getInputStream().bufferedReader()
                while (!reader.readLine().isNullOrEmpty()) { /* Read request headers. */ }
                socket.getOutputStream().apply {
                    write(("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: " +
                        payload.size + "\r\nConnection: close\r\n\r\n").toByteArray())
                    // Throttle enough bytes for DownloadManager to publish intermediate progress.
                    for (offset in 0 until payload.size / 2 step 16 * 1024) {
                        write(payload, offset, 16 * 1024)
                        flush()
                        TimeUnit.MILLISECONDS.sleep(150)
                    }
                    bodyStarted.countDown()
                    check(finishTransfer.await(15, TimeUnit.SECONDS))
                    write(payload, payload.size / 2, payload.size / 2)
                    flush()
                }
            }
        }
        val database = if (useApplicationComponent) null else createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java), Dispatchers.IO,
        )
        val component = AndroidApplicationComponent.from(context)
        val dao = database?.aiModelDao() ?: component.aiModelDao
        val files = ModelDownloadFiles(root)
        var requestId: Long? = null
        var activity: ActivityScenario<MainActivity>? = null
        var progressCollection: Job? = null
        try {
            dao.upsert(AiModelEntity(
                id = modelId, name = "Download fixture", publisher = "Test", description = "Test",
                parameterCount = 1, variant = "test", quantization = null, sizeBytes = 123,
                contextLength = null, license = "test", capabilities = emptyList(), supportedBackends = emptyList(),
                minLiteRtLmVersion = null, requiresAuthentication = true,
                downloadUrl = "http://127.0.0.1:" + server.localPort + "/" + modelId + ".litertlm",
            ))
            val downloads = if (useApplicationComponent) component.modelDownloads
                else DefaultModelDownloads(dao, adapter, files, AppDispatchers())
            downloads.download(modelId)
            requestId = dao.get(modelId)!!.downloadId
            assertNotNull(requestId)
            val progress = MutableStateFlow<ModelDownload?>(null)
            val progressObserver = DefaultDownloadProgressObserver(dao, adapter, files, AppDispatchers())
            progressCollection = CoroutineScope(currentCoroutineContext()).launch {
                progressObserver.observe().collect { updates ->
                    updates[modelId]?.let { progress.value = it }
                }
            }
            val partial = withTimeout(20_000) {
                progress.first { it != null && it.bytesDownloaded > 0 && it.bytesDownloaded < payload.size }
            }!!
            assertEquals(payload.size.toLong(), partial.totalBytes)
            assertEquals(DownloadState.QUEUED, dao.get(modelId)!!.downloadState)
            assertNull(dao.get(modelId)!!.totalBytes)
            if (recreateActivity) {
                withContext(Dispatchers.IO) { assertTrue(bodyStarted.await(10, TimeUnit.SECONDS)) }
                activity = ActivityScenario.launch(MainActivity::class.java)
                activity.recreate()
                assertEquals(requestId, dao.get(modelId)!!.downloadId)
                val requests = withContext(Dispatchers.IO) { adapter.query() }
                assertEquals(1, requests.count { it.url == dao.get(modelId)!!.downloadUrl })
                assertNotEquals(DownloadState.DOWNLOADED, dao.get(modelId)!!.downloadState)
            }
            finishTransfer.countDown()
            val transferred = withTimeout(45_000) {
                var completed: SystemDownload? = null
                while (completed == null) {
                    val request = withContext(Dispatchers.IO) {
                        adapter.query().single { it.id == requestId }
                    }
                    assertNotEquals("Download failed: " + request.failure, TransferStatus.FAILED, request.status)
                    if (request.status == TransferStatus.SUCCESSFUL) completed = request else delay(200)
                }
                checkNotNull(completed)
            }
            withTimeout(10_000) {
                while (dao.get(modelId)!!.downloadState != DownloadState.DOWNLOADED) delay(100)
            }
            val persisted = dao.get(modelId)!!
            assertArrayEquals(payload, withContext(Dispatchers.IO) { File(persisted.localPath!!).readBytes() })
            assertEquals(payload.size.toLong(), transferred.bytes)
            assertEquals(payload.size.toLong(), persisted.totalBytes)
            downloads.download(modelId)
            assertEquals(requestId, dao.get(modelId)!!.downloadId)
            response.get(5, TimeUnit.SECONDS)
            downloads.delete(modelId)
            assertEquals(DownloadState.NOT_DOWNLOADED, dao.get(modelId)!!.downloadState)
            assertNull(dao.get(modelId)!!.localPath)
            assertEquals(persisted.name, dao.get(modelId)!!.name)
            assertTrue(withContext(Dispatchers.IO) { !File(persisted.localPath!!).exists() })
            assertTrue(withContext(Dispatchers.IO) { adapter.query().none { it.id == requestId } })
        } finally {
            finishTransfer.countDown()
            progressCollection?.cancelAndJoin()
            activity?.close()
            withContext(Dispatchers.IO) {
                requestId?.let(adapter::remove)
                dao.get(modelId)?.downloadToken?.let { files.delete(modelId, it) }
                dao.delete(modelId)
                database?.close()
                server.close()
                executor.shutdownNow()
                if (!useApplicationComponent) root.deleteRecursively()
            }
        }
    }
}
