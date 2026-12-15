package dev.nesyou.scopai

import android.accessibilityservice.AccessibilityService
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.data.models.downloads.ModelDownloadFiles
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.di.AndroidApplicationComponent
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import dev.nesyou.scopai.SnackbarContentWithOverlays as ContentWithOverlays

class ModelDownloadsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun publicModelActionsFollowStateAndForwardTheModelId() {
        val download = mutableStateOf(ModelDownload())
        val events = mutableListOf<AiModelsEvent>()
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays {
                    ModelSheetTestContent(ImmutableList(model.copy(download = download.value)), events)
                }
            }
        }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Download").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { events.isNotEmpty() }
        assertEquals(listOf(AiModelsEvent.Download("test")), events)
        compose.runOnIdle { download.value = ModelDownload(status = DownloadStatus.QUEUED) }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitUntil(5_000) { events.lastOrNull() == AiModelsEvent.Cancel("test") }
        assertEquals(AiModelsEvent.Cancel("test"), events.last())
        compose.runOnIdle {
            download.value = ModelDownload(status = DownloadStatus.FAILED, failure = DownloadFailure.INSUFFICIENT_STORAGE)
        }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Not enough storage. Free some space and try again.").assertExists()
        compose.onNodeWithText("Retry").performClick()
        compose.waitUntil(5_000) { events.lastOrNull() == AiModelsEvent.Retry("test") }
        assertEquals(AiModelsEvent.Retry("test"), events.last())
        compose.runOnIdle {
            download.value = ModelDownload(status = DownloadStatus.CANCELING, failure = DownloadFailure.CLEANUP_FAILED)
        }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Retry").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { events.lastOrNull() == AiModelsEvent.Cancel("test") }
        assertEquals(AiModelsEvent.Cancel("test"), events.last())
        compose.runOnIdle { download.value = ModelDownload(status = DownloadStatus.DOWNLOADED, localPath = "/models/test") }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Use model").assertIsEnabled()
        compose.onNodeWithContentDescription("More options for Test model").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.waitUntil(5_000) { events.lastOrNull() == AiModelsEvent.Remove("test") }
        assertEquals(AiModelsEvent.Remove("test"), events.last())
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Use model").performClick()
        compose.waitUntil(5_000) { events.lastOrNull() == AiModelsEvent.Use("test") }
        assertEquals(AiModelsEvent.Use("test"), events.last())
        compose.onNodeWithText("Choose your AI").assertDoesNotExist()
    }

    @Test
    fun progressSupportsUnknownLengthAndFilesLargerThanTwoGiB() {
        val download = mutableStateOf(ModelDownload(status = DownloadStatus.DOWNLOADING, bytesDownloaded = 4_000_000_000))
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays { ModelSheetTestContent(ImmutableList(model.copy(download = download.value))) }
            }
        }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Download progress for Test model").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate),
        )
        compose.runOnIdle { download.value = download.value.copy(totalBytes = 5_000_000_000) }
        compose.onNodeWithContentDescription("Download progress for Test model").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.8f, 0f..1f)),
        )
        compose.runOnIdle { download.value = download.value.copy(status = DownloadStatus.PAUSED) }
        compose.onNodeWithText("Waiting for a connection or an unmetered network.").assertExists()
        compose.onNodeWithText("Cancel").assertIsEnabled()
    }

    @Test
    fun downloadedModelsAppearBeforeAvailableModels() {
        val ready = model.copy(id = "ready", name = "Ready model",
            download = ModelDownload(DownloadStatus.DOWNLOADED, localPath = "/models/ready"))
        val available = model.copy(id = "available", name = "Available model")
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContentWithOverlays { ModelSheetTestContent(ImmutableList(available, ready)) }
            }
        }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Ready model").assertIsDisplayed()
        val readyTop = compose.onNodeWithText("Ready model").fetchSemanticsNode().boundsInRoot.top
        val availableTop = compose.onNodeWithText("Available model").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Downloaded model must be listed first", readyTop < availableTop)
        compose.onNodeWithContentDescription("More options for Available model").performClick()
        compose.onNodeWithText("Remove").assertDoesNotExist()
    }

    @Test
    fun selectionSurvivesActivityRecreationAndDeletingTheModelClearsIt() = runBlocking {
        val context = compose.activity.applicationContext
        val component = AndroidApplicationComponent.from(context)
        val dao = component.aiModelDao
        // Remove fixtures left by an interrupted instrumentation run.
        dao.getAll().first().filter { it.id.startsWith("selection-fixture-") }.forEach { fixture ->
            component.modelRepository.clearSelectedModel(fixture.id)
            component.modelDownloads.delete(fixture.id)
            dao.delete(fixture.id)
        }
        val previousSelection = component.modelRepository.getSelectedModel().first()
        val modelId = "selection-fixture-" + UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        val files = ModelDownloadFiles(context.getExternalFilesDir(null)?.resolve("models"))
        files.prepare()
        val completed = files.completedDestination(modelId, token)
        completed.writeBytes(byteArrayOf(1, 2, 3, 4))
        files.claim(modelId, token)
        val catalogModel = dao.getAll().first().first()
        dao.upsert(catalogModel.copy(
            id = modelId, name = "Downloaded fixture", downloadState = DownloadState.DOWNLOADED,
            downloadToken = token, downloadId = null, localPath = completed.absolutePath,
            totalBytes = 4, downloadFailure = null,
            downloadUrl = "https://example.com/$modelId.litertlm",
        ))
        try {
            compose.onNodeWithText(previousSelection?.name ?: "Choose AI model").performScrollTo().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithContentDescription("Use model Downloaded fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("Use model Downloaded fixture").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Downloaded fixture").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText("Choose your AI").fetchSemanticsNodes().isEmpty()
            }
            compose.activityRule.scenario.recreate()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Downloaded fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Downloaded fixture").assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Selected Downloaded fixture").assertIsNotEnabled()
            compose.onNodeWithContentDescription("More options for Downloaded fixture").performClick()
            compose.onNodeWithText("Remove").performClick()
            compose.waitUntil(5_000) {
                runBlocking { dao.get(modelId)?.downloadState == DownloadState.NOT_DOWNLOADED }
            }
            compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
            compose.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasContentDescription("Download Downloaded fixture"))
            compose.onNodeWithContentDescription("Download Downloaded fixture").assertIsEnabled()
            org.junit.Assert.assertTrue(
                InstrumentationRegistry.getInstrumentation().uiAutomation
                    .performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK),
            )
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Choose AI model")
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            compose.onNodeWithText("Choose AI model").assertIsDisplayed()
            assertEquals(DownloadState.NOT_DOWNLOADED, dao.get(modelId)!!.downloadState)
            org.junit.Assert.assertFalse(completed.exists())
        } finally {
            component.modelRepository.clearSelectedModel(modelId)
            previousSelection?.let { component.modelRepository.selectModel(it.id) }
            dao.delete(modelId)
            files.delete(modelId, token)
        }
    }

    private val model = AiModel(
        id = "test", name = "Test model", publisher = "Test", description = "Public model",
        parameterCount = 1, variant = "test", quantization = null, sizeBytes = 5_000_000_000,
        contextLength = null, license = "test", capabilities = ImmutableList(),
        supportedBackends = ImmutableList(), minLiteRtLmVersion = null,
        requiresAuthentication = true, downloadUrl = "https://example.com/model.litertlm",
    )
}
