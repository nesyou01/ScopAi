package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nesyou.scopai.ui.core.components.AppSnackbarProvider
import dev.nesyou.scopai.ui.core.components.SnackbarHostState
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.resources.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SnackbarTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun hostHonorsAccessibilityTimeoutBeforeDismissing() {
        val host = SnackbarHostState()
        val accessibility = object : androidx.compose.ui.platform.AccessibilityManager {
            override fun calculateRecommendedTimeoutMillis(
                originalTimeoutMillis: Long,
                containsIcons: Boolean,
                containsText: Boolean,
                containsControls: Boolean,
            ): Long = 8_000L
        }
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                GrainAITheme {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalAccessibilityManager provides accessibility,
                    ) {
                        AppSnackbarProvider(hostState = host) {
                            androidx.compose.runtime.LaunchedEffect(Unit) {
                                host.showSnackbar(R.string.chat_save_error)
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(5_000)
        compose.runOnIdle {
            assertEquals(R.string.chat_save_error, host.currentSnackbarData?.visuals?.message)
        }
        compose.mainClock.advanceTimeBy(4_000)
        compose.runOnIdle { org.junit.Assert.assertNull(host.currentSnackbarData) }
    }

    @Test fun sharedHostShowsErrorsAndInvokesRetry() {
        val host = SnackbarHostState()
        var retries = 0
        val error = mutableStateOf<Any?>(null)
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                GrainAITheme {
                    AppSnackbarProvider(hostState = host) {
                        LaunchedEffect(error.value) {
                            if (error.value != null) {
                                val result = host.showSnackbar(
                                    message = R.string.chat_messages_load_error,
                                    actionLabel = R.string.history_retry,
                                    withDismissAction = true,
                                )
                                if (result == SnackbarResult.ActionPerformed) retries++
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { error.value = IllegalStateException("failure") }
        compose.onNodeWithText("Couldn’t load messages.").assertIsDisplayed()
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        val layout = compose.onNodeWithText("Try again").fetchSemanticsNode().layoutInfo
        val point = compose.runOnIdle {
            layout.coordinates.localToScreen(
                androidx.compose.ui.geometry.Offset(layout.width / 2f, layout.height / 2f),
            )
        }
        val downTime = android.os.SystemClock.uptimeMillis()
        for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
            val event = android.view.MotionEvent.obtain(
                downTime, android.os.SystemClock.uptimeMillis(), action, point.x, point.y, 0,
            )
            try { automation.injectInputEvent(event, true) } finally { event.recycle() }
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, retries) }
    }
}
