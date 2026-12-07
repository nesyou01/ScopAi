package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.height
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun welcomeExplainsThatNoModelIsConnected() {
        compose.onNodeWithText("Everyday").assertIsDisplayed()
        compose.onNodeWithText("A little help.\nAll yours.").assertIsDisplayed()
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
        compose.onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun composerRemainsReachableInShortViewport() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                dev.nesyou.scopai.ui.core.theme.GrainAITheme {
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.height(180.dp),
                    ) {
                        dev.nesyou.scopai.ui.chat.ChatUi(dev.nesyou.scopai.ui.chat.ChatState)
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Send message")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun draftSurvivesActivityRecreation() {
        compose.onNodeWithText("What’s on your mind?").performTextInput("A weekend project")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("A weekend project").assertIsDisplayed()
    }
}
