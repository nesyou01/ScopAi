package dev.nesyou.scopai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CircuitEntryPointTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainDestinationRendersAndSurvivesActivityRecreation() {
        compose.onNodeWithTag("main-screen").assertIsDisplayed()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithTag("main-screen").assertIsDisplayed()
    }
}
