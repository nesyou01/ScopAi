package dev.nesyou.scopai

import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun backFromSettingsReturnsToChat() {
        openSettings()

        pressBack()

        compose.onNodeWithTag("chat-screen").assertIsDisplayed()
        compose.runOnIdle { assertFalse(compose.activity.isFinishing) }
    }

    @Test
    fun settingsSurvivesActivityRecreationAndBackReturnsToChat() {
        openSettings()

        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("chat-screen").assertDoesNotExist()
        pressBack()

        compose.onNodeWithTag("chat-screen").assertIsDisplayed()
    }

    @Test
    fun backClosesDrawerBeforeLeavingSettings() {
        openSettings()
        compose.onNodeWithContentDescription("Open sidebar").performClick()
        compose.onNodeWithContentDescription("Close sidebar").assertIsDisplayed()

        pressBack()

        compose.onNodeWithContentDescription("Close sidebar").assertIsNotDisplayed()
        compose.onNodeWithTag("chat-screen").assertDoesNotExist()
        pressBack()
        compose.onNodeWithTag("chat-screen").assertIsDisplayed()
    }

    private fun pressBack() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    private fun openSettings() {
        compose.onNodeWithTag("chat-screen").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open sidebar").performClick()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("chat-screen").assertDoesNotExist()
    }
}
