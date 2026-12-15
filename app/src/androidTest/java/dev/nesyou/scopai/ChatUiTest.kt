package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.slack.circuit.overlay.LocalOverlayState
import com.slack.circuit.overlay.OverlayState
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.chat.ChatState
import dev.nesyou.scopai.ui.conversation.chat.ChatUi
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import dev.nesyou.scopai.SnackbarContentWithOverlays as ContentWithOverlays

@RunWith(AndroidJUnit4::class)
class ChatUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun modelSheetDisplaysTheLocalCatalogWithPublicDownloadActions() = runTest {
        val application = compose.activity.application as ScopAiApplication
        val first = application.component.modelRepository.getModels().first().first()
            .copy(download = ModelDownload())
        val models = mutableStateOf(ImmutableList(first))
        var overlayState = OverlayState.UNAVAILABLE
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                GrainAITheme {
                    ContentWithOverlays {
                        val currentOverlayState = LocalOverlayState.current
                        SideEffect { overlayState = currentOverlayState }
                        ModelSheetTestContent(models.value)
                    }
                }
            }
        }

        compose.onNodeWithText("Choose AI model").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(first.name).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(first.name).assertIsDisplayed()
        compose.runOnIdle { assertEquals(OverlayState.SHOWING, overlayState) }
        compose.onAllNodesWithText("Download")[0].assertIsEnabled()
        compose.onNodeWithText("Use model").assertDoesNotExist()
        compose.onNodeWithContentDescription("More options for ${first.name}").performClick()
        compose.onNodeWithText("Copy model ID").assertIsDisplayed()
        compose.onNodeWithText("View model details").performClick()
        compose.onNodeWithText(first.description).assertIsDisplayed()
        compose.onNodeWithText(first.license, substring = true).assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()

        compose.runOnIdle {
            models.value = ImmutableList(first.copy(name = "Updated while sheet is open"))
        }
        compose.onNodeWithText("Updated while sheet is open").assertIsDisplayed()
    }

    @Test
    fun welcomeExplainsThatNoModelIsConnected() {
        compose.onNodeWithText("Choose AI model").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("A little help.\nAll yours.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Demo · no model connected").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun suggestionFillsAnEditableDraft() {
        compose.onNodeWithText("Find a starting point").performScrollTo().performClick()
        compose.onNodeWithText("Help me turn an idea into a plan.").assertIsDisplayed()
            .performTextInput(" Let's begin.")
        compose.onNodeWithText("Help me turn an idea into a plan.", substring = true)
            .assertTextContains("Let's begin.", substring = true)
        compose.onNodeWithContentDescription("Send message").assertIsEnabled()
    }

    @Test
    fun composerRemainsReachableInShortViewport() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                dev.nesyou.scopai.ui.core.theme.GrainAITheme {
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.height(180.dp),
                    ) {
                        ContentWithOverlays {
                            ChatUi(ChatState(models = null))
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Send message").assertIsDisplayed()
    }

    @Test
    fun draftSurvivesActivityRecreation() {
        compose.onNodeWithText("What’s on your mind?").performTextInput("A weekend project")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("A weekend project").assertIsDisplayed()
    }
}
