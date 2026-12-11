package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.chat.ChatEvent
import dev.nesyou.scopai.ui.chat.ChatPresenter
import dev.nesyou.scopai.ui.chat.ChatState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class ChatPresenterTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun downloadActionsReachTheServiceAndFailuresRemainVisibleUntilDismissed() {
        val downloads = RecordingDownloads()
        val repository = object : TestModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> = flow { emit(ImmutableList()) }
        }
        val presenter = ChatPresenter(repository, downloads)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val state = presenter.present()
                SideEffect { latest = state }
            }
        }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.DownloadModel("one")) }
        compose.waitUntil(5_000) { downloads.actions.contains("download:one") }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.CancelDownload("one")) }
        compose.waitUntil(5_000) { downloads.actions.contains("cancel:one") }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.RetryDownload("two")) }
        compose.waitUntil(5_000) { downloads.actions.contains("retry:two") }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.DownloadModel("fail")) }
        compose.waitUntil(5_000) { latest?.downloadActionFailed == true }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.DismissDownloadError) }
        compose.waitUntil(5_000) { latest?.downloadActionFailed == false }
        assertEquals(listOf("download:one", "cancel:one", "retry:two", "download:fail"), downloads.actions)
    }

    @Test
    fun repositoryUpdatesFollowTheScreenLifecycle() {
        val models = MutableStateFlow(ImmutableList(queuedModel()))
        val subscriptions = AtomicInteger()
        val repository = object : TestModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> =
                models.onStart { subscriptions.incrementAndGet() }
        }
        val downloads = RecordingDownloads()
        val presenter = ChatPresenter(repository, downloads)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val state = presenter.present()
                SideEffect { latest = state }
            }
        }
        compose.waitUntil(5_000) { latest?.models?.size == 1 }
        models.value = ImmutableList(queuedModel().copy(
            download = ModelDownload(DownloadStatus.DOWNLOADING, 4_000_000_000, 5_000_000_000),
        ))
        compose.waitUntil(5_000) { latest?.models?.single()?.download?.bytesDownloaded == 4_000_000_000L }
        models.value = ImmutableList(models.value.single().copy(name = "Updated catalog name"))
        compose.waitUntil(5_000) { latest?.models?.single()?.name == "Updated catalog name" }
        assertEquals(5_000_000_000L, latest!!.models!!.single().download.totalBytes)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitUntil(5_000) { models.subscriptionCount.value == 0 }
        models.value = ImmutableList(models.value.single().copy(
            download = ModelDownload(DownloadStatus.DOWNLOADING, 4_500_000_000, 5_000_000_000),
        ))
        assertEquals(4_000_000_000L, latest.models!!.single().download.bytesDownloaded)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(5_000) { latest.models?.single()?.download?.bytesDownloaded == 4_500_000_000L }
        assertTrue(subscriptions.get() >= 2)
        assertTrue(downloads.actions.isEmpty())
    }

    @Test
    fun onlyDownloadedModelsCanBeSelectedAndDeletingClearsTheSelection() {
        val ready = queuedModel().copy(
            download = ModelDownload(DownloadStatus.DOWNLOADED, localPath = "/models/active"),
        )
        val catalog = MutableStateFlow(ImmutableList(ready, queuedModel().copy(id = "pending")))
        val repository = object : TestModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> = catalog
        }
        val downloads = RecordingDownloads()
        val presenter = ChatPresenter(repository, downloads)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val state = presenter.present()
                SideEffect { latest = state }
            }
        }
        compose.waitUntil(5_000) { latest?.models?.size == 2 }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.UseModel("pending")) }
        compose.runOnIdle { assertNull(latest!!.selectedModel) }
        compose.runOnIdle { latest!!.eventSink(ChatEvent.UseModel("active")) }
        compose.waitUntil(5_000) { latest?.selectedModel?.id == "active" }
        downloads.pendingDelete = CompletableDeferred()
        compose.runOnIdle { latest!!.eventSink(ChatEvent.DeleteModel("active")) }
        compose.waitUntil(5_000) { downloads.actions.contains("delete:active") && latest?.selectedModel == null }
        downloads.pendingDelete!!.complete(Unit)
    }

    @Test
    fun selectedModelUsesCurrentCatalogDataAndHidesUnavailableModels() {
        val ready = queuedModel().copy(
            download = ModelDownload(DownloadStatus.DOWNLOADED, localPath = "/models/active"),
        )
        val catalog = MutableStateFlow(ImmutableList(ready))
        val repository = object : TestModelRepository(initialSelectedModelId = "active") {
            override fun getModels(): Flow<ImmutableList<AiModel>> = catalog
        }
        val presenter = ChatPresenter(repository, RecordingDownloads())
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val state = presenter.present()
                SideEffect { latest = state }
            }
        }
        compose.waitUntil(5_000) { latest?.selectedModel?.name == "Active model" }
        catalog.value = ImmutableList(ready.copy(name = "Renamed"))
        compose.waitUntil(5_000) { latest?.selectedModel?.name == "Renamed" }
        catalog.value = ImmutableList(ready.copy(download = ModelDownload()))
        compose.waitUntil(5_000) { latest?.selectedModel == null }
        catalog.value = ImmutableList(ready.copy(download = ModelDownload(DownloadStatus.DOWNLOADED)))
        compose.waitUntil(5_000) { latest?.models?.single()?.download?.status == DownloadStatus.DOWNLOADED }
        compose.runOnIdle { assertNull(latest?.selectedModel) }
    }

    private open class TestModelRepository(initialSelectedModelId: String? = null) : ModelRepository {
        private val selectedModelId = MutableStateFlow(initialSelectedModelId)

        override fun getModels(): Flow<ImmutableList<AiModel>> = flowOf(ImmutableList())

        override fun getSelectedModel(): Flow<AiModel?> = getModels().combine(selectedModelId) { models, id ->
            models.firstOrNull {
                it.id == id && it.download.status == DownloadStatus.DOWNLOADED &&
                    !it.download.localPath.isNullOrBlank()
            }
        }

        override suspend fun selectModel(modelId: String) {
            getModels().first().firstOrNull {
                it.id == modelId && it.download.status == DownloadStatus.DOWNLOADED &&
                    !it.download.localPath.isNullOrBlank()
            }?.let { selectedModelId.value = it.id }
        }

        override suspend fun clearSelectedModel(modelId: String) {
            if (selectedModelId.value == modelId) selectedModelId.value = null
        }
    }

    private fun queuedModel() = AiModel(
        id = "active", name = "Active model", publisher = "Test", description = "Test",
        parameterCount = 1, variant = "test", quantization = null, sizeBytes = 5_000_000_000,
        contextLength = null, license = "test", capabilities = ImmutableList(),
        supportedBackends = ImmutableList(), minLiteRtLmVersion = null,
        requiresAuthentication = false, downloadUrl = "https://example.com/active",
        download = ModelDownload(status = DownloadStatus.QUEUED),
    )

    private class RecordingDownloads : ModelDownloads {
        val actions = mutableListOf<String>()
        var pendingDelete: CompletableDeferred<Unit>? = null
        override suspend fun download(modelId: String) {
            actions += "download:$modelId"
            if (modelId == "fail") error("Service unavailable")
        }
        override suspend fun cancel(modelId: String) { actions += "cancel:$modelId" }
        override suspend fun retry(modelId: String) { actions += "retry:$modelId" }
        override suspend fun delete(modelId: String) {
            actions += "delete:$modelId"
            pendingDelete?.await()
        }
    }

    @Test
    fun modelsAreNullUntilTheCatalogEmitsAnEmptyList() {
        val request = CompletableDeferred<ImmutableList<AiModel>>()
        val repository = object : TestModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> = flow { emit(request.await()) }
        }
        val presenter = ChatPresenter(repository, RecordingDownloads())
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val state = presenter.present()
                SideEffect { latest = state }
            }
        }
        compose.runOnIdle {
            assertNotNull(latest)
            assertNull(latest!!.models)
        }

        request.complete(ImmutableList())
        compose.waitUntil(5_000) { latest?.models != null }
        compose.runOnIdle {
            assertTrue(latest!!.models!!.isEmpty())
        }
    }
}
