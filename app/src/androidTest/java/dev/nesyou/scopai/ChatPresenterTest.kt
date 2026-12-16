package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.slack.circuit.overlay.OverlayHost
import com.slack.circuit.overlay.ReadOnlyOverlayApi
import com.slack.circuit.overlay.rememberOverlayHost
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.chat.ChatEvent
import dev.nesyou.scopai.ui.conversation.chat.ChatPresenter
import dev.nesyou.scopai.ui.conversation.chat.ChatState
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import dev.nesyou.scopai.SnackbarContentWithOverlays as ContentWithOverlays

@OptIn(ReadOnlyOverlayApi::class)
@RunWith(AndroidJUnit4::class)
class ChatPresenterTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var overlayHost: OverlayHost
    private val messageDatabase = lazy {
        createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().targetContext,
                ScopAiDatabase::class.java,
            ),
            Dispatchers.IO,
        )
    }

    @After
    fun closeMessageDatabase() {
        if (messageDatabase.isInitialized()) messageDatabase.value.close()
    }

    private fun createPresenter(repository: ModelRepository, downloads: ModelDownloads) =
        ChatPresenter(
            repository, downloads, MessagesPager(messageDatabase.value.chatDao()),
            createTestChatGenerationController(repository, downloads,
                dev.nesyou.scopai.data.chat.repository.DefaultChatRepository(messageDatabase.value.chatDao())),
            null, com.slack.circuit.runtime.Navigator.NoOp,
        )

    @Test
    fun downloadActionsReachTheService() {
        val downloads = RecordingDownloads()
        val repository = object : FakeModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> = flow { emit(ImmutableList()) }
        }
        val presenter = createPresenter(repository, downloads)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays(overlayHost = rememberOverlayHost().also { overlayHost = it }) {
                    val state = presenter.present()
                    SideEffect { latest = state }
                }
            }
        }
        compose.waitUntil(5_000) { latest != null }
        chooseModelAction(latest!!, AiModelsEvent.Download("one"))
        compose.waitUntil(5_000) { downloads.actions.contains("download:one") }
        chooseModelAction(latest!!, AiModelsEvent.Cancel("one"))
        compose.waitUntil(5_000) { downloads.actions.contains("cancel:one") }
        chooseModelAction(latest!!, AiModelsEvent.Retry("two"))
        compose.waitUntil(5_000) { downloads.actions.contains("retry:two") }
        chooseModelAction(latest!!, AiModelsEvent.Download("fail"))
        compose.waitUntil(5_000) { downloads.actions.contains("download:fail") }
        assertEquals(listOf("download:one", "cancel:one", "retry:two", "download:fail"), downloads.actions)
    }

    @Test
    fun repositoryUpdatesFollowTheScreenLifecycle() {
        val models = MutableStateFlow(ImmutableList(queuedModel()))
        val subscriptions = AtomicInteger()
        val repository = object : FakeModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> =
                models.onStart { subscriptions.incrementAndGet() }
        }
        val downloads = RecordingDownloads()
        val presenter = createPresenter(repository, downloads)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays(overlayHost = rememberOverlayHost().also { overlayHost = it }) {
                    val state = presenter.present()
                    SideEffect { latest = state }
                }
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
        val repository = object : FakeModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> = catalog
        }
        val downloads = RecordingDownloads()
        val presenter = createPresenter(repository, downloads)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays(overlayHost = rememberOverlayHost().also { overlayHost = it }) {
                    val state = presenter.present()
                    SideEffect { latest = state }
                }
            }
        }
        compose.waitUntil(5_000) { latest?.models?.size == 2 }
        chooseModelAction(latest!!, AiModelsEvent.Use("pending"))
        compose.runOnIdle { assertNull(latest!!.selectedModel) }
        chooseModelAction(latest!!, AiModelsEvent.Use("active"))
        compose.waitUntil(5_000) { latest?.selectedModel?.id == "active" }
        downloads.pendingDelete = CompletableDeferred()
        chooseModelAction(latest!!, AiModelsEvent.Remove("active"))
        compose.waitUntil(5_000) { downloads.actions.contains("delete:active") && latest?.selectedModel == null }
        downloads.pendingDelete!!.complete(Unit)
    }

    @Test
    fun selectedModelUsesCurrentCatalogDataAndHidesUnavailableModels() {
        val ready = queuedModel().copy(
            download = ModelDownload(DownloadStatus.DOWNLOADED, localPath = "/models/active"),
        )
        val catalog = MutableStateFlow(ImmutableList(ready))
        val repository = object : FakeModelRepository(initialSelectedModelId = "active") {
            override fun getModels(): Flow<ImmutableList<AiModel>> = catalog
        }
        val presenter = createPresenter(repository, RecordingDownloads())
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays(overlayHost = rememberOverlayHost().also { overlayHost = it }) {
                    val state = presenter.present()
                    SideEffect { latest = state }
                }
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

    private fun chooseModelAction(state: ChatState, event: AiModelsEvent) {
        compose.runOnIdle { state.eventSink(ChatEvent.ShowModels) }
        compose.waitUntil(5_000) { overlayHost.currentOverlayData != null }
        compose.runOnIdle { overlayHost.currentOverlayData!!.finish(event) }
        compose.waitUntil(5_000) { overlayHost.currentOverlayData == null }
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
        val repository = object : FakeModelRepository() {
            override fun getModels(): Flow<ImmutableList<AiModel>> = flow { emit(request.await()) }
        }
        val presenter = createPresenter(repository, RecordingDownloads())
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays(overlayHost = rememberOverlayHost().also { overlayHost = it }) {
                    val state = presenter.present()
                    SideEffect { latest = state }
                }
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
