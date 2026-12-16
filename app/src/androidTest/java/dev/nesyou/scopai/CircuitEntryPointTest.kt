package dev.nesyou.scopai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.data.chat.paging.ConversationsPager
import dev.nesyou.scopai.data.chat.repository.DefaultChatRepository
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import dev.nesyou.scopai.ui.conversation.history.HistoryPresenter
import dev.nesyou.scopai.ui.conversation.history.HistoryUi
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CircuitEntryPointTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun historySearchesPersistedConversationsAndRestoresItsQuery() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java),
            Dispatchers.IO,
        )
        try {
            val dao = database.chatDao()
            val repository = DefaultChatRepository(dao)
            repository.send(null, "A calmer morning")
            repository.send(null, "Explain something complex in a simple way.")
            val presenter = HistoryPresenter(ConversationsPager(dao), repository, compose.activity.component.chatGenerationController)
            compose.activityRule.scenario.onActivity { activity ->
                activity.findViewById<android.view.ViewGroup>(android.R.id.content).removeAllViews()
            }
            val restoration = StateRestorationTester(compose)
            restoration.setContent {
                GrainAITheme { dev.nesyou.scopai.ui.core.components.AppSnackbarProvider { HistoryUi(presenter.present {}) } }
            }

            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Explain something complex in a simple way.")
                    .fetchSemanticsNodes().isNotEmpty()
            }

            val search = hasSetTextAction() and hasAnyAncestor(hasTestTag("history-screen"))
            compose.onNode(search).performTextInput("calmer")
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Explain something complex in a simple way.")
                    .fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText("A calmer morning").assertIsDisplayed()

            restoration.emulateSavedInstanceStateRestore()

            compose.onNode(search).assertTextContains("calmer")
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("A calmer morning").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("A calmer morning").assertIsDisplayed()
            compose.onNodeWithText("Explain something complex in a simple way.").assertDoesNotExist()
        } finally {
            database.close()
        }
    }

    @Test
    fun mainDestinationRendersAndSurvivesActivityRecreation() {
        compose.onNodeWithTag("main-screen").assertIsDisplayed()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithTag("main-screen").assertIsDisplayed()
    }
}
