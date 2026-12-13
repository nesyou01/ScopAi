package dev.nesyou.scopai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CircuitEntryPointTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun historySubScreenPreservesSearchWhenDrawerReopensAndActivityRecreates() {
        compose.onNodeWithContentDescription("Open sidebar").performClick()
        compose.onNodeWithTag("history-screen").assertIsDisplayed()
        compose.onNodeWithText("Explain something complex in a simple way.").assertIsDisplayed()

        val search = hasSetTextAction() and hasAnyAncestor(hasTestTag("history-screen"))
        compose.onNode(search).performTextInput("calmer")
        compose.onNodeWithText("A calmer morning").assertIsDisplayed()
        compose.onNodeWithText("Explain something complex in a simple way.").assertDoesNotExist()

        compose.onNodeWithContentDescription("Close sidebar").performClick()
        compose.onNodeWithContentDescription("Open sidebar").performClick()
        compose.onNode(search).assertTextContains("calmer")
        compose.onNodeWithText("A calmer morning").assertIsDisplayed()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithTag("history-screen").assertIsDisplayed()
        compose.onNode(search).assertTextContains("calmer")
        compose.onNodeWithText("A calmer morning").assertIsDisplayed()
        compose.onNodeWithText("Explain something complex in a simple way.").assertDoesNotExist()
    }

    @Test
    fun mainDestinationRendersAndSurvivesActivityRecreation() {
        compose.onNodeWithTag("main-screen").assertIsDisplayed()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithTag("main-screen").assertIsDisplayed()
    }
}
