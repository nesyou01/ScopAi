package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.chat.ChatEvent
import dev.nesyou.scopai.ui.chat.ChatState
import dev.nesyou.scopai.ui.chat.ChatUi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModelDownloadsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun publicModelActionsFollowStateAndForwardTheModelId() {
        val download = mutableStateOf(ModelDownload())
        val events = mutableListOf<ChatEvent>()
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ChatUi(ChatState(ImmutableList(model.copy(download = download.value)), eventSink = events::add))
            }
        }
        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.onNodeWithText("Download").assertIsEnabled().performClick()
        assertEquals(listOf(ChatEvent.DownloadModel("test")), events)
        compose.runOnIdle { download.value = ModelDownload(status = DownloadStatus.QUEUED) }
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(ChatEvent.CancelDownload("test"), events.last())
        compose.runOnIdle {
            download.value = ModelDownload(status = DownloadStatus.FAILED, failure = DownloadFailure.INSUFFICIENT_STORAGE)
        }
        compose.onNodeWithText("Not enough storage. Free some space and try again.").assertExists()
        compose.onNodeWithText("Retry").performClick()
        assertEquals(ChatEvent.RetryDownload("test"), events.last())
        compose.runOnIdle {
            download.value = ModelDownload(status = DownloadStatus.CANCELING, failure = DownloadFailure.CLEANUP_FAILED)
        }
        compose.onNodeWithText("Retry").assertIsEnabled().performClick()
        assertEquals(ChatEvent.CancelDownload("test"), events.last())
        compose.runOnIdle { download.value = ModelDownload(status = DownloadStatus.DOWNLOADED, localPath = "/models/test") }
        compose.onNodeWithContentDescription("Downloaded Test model").assertIsNotEnabled()
        compose.onNodeWithText("Use model").assertDoesNotExist()
    }

    @Test
    fun progressSupportsUnknownLengthAndFilesLargerThanTwoGiB() {
        val download = mutableStateOf(ModelDownload(status = DownloadStatus.DOWNLOADING, bytesDownloaded = 4_000_000_000))
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent { ChatUi(ChatState(ImmutableList(model.copy(download = download.value)))) }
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

    private val model = AiModel(
        id = "test", name = "Test model", publisher = "Test", description = "Public model",
        parameterCount = 1, variant = "test", quantization = null, sizeBytes = 5_000_000_000,
        contextLength = null, license = "test", capabilities = ImmutableList(),
        supportedBackends = ImmutableList(), minLiteRtLmVersion = null,
        requiresAuthentication = true, downloadUrl = "https://example.com/model.litertlm",
    )
}
