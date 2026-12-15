package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.test.FakeNavigator
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.data.chat.repository.DefaultChatRepository
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import dev.nesyou.scopai.ui.conversation.chat.ChatEvent
import dev.nesyou.scopai.ui.conversation.chat.ChatPresenter
import dev.nesyou.scopai.ui.conversation.chat.ChatState
import dev.nesyou.scopai.ui.conversation.chat.ChatUi
import dev.nesyou.scopai.ui.core.components.LocalSnackbarHostState
import dev.nesyou.scopai.ui.core.components.SnackbarHostState
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.navigation.ChatScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import dev.nesyou.scopai.SnackbarContentWithOverlays as ContentWithOverlays

@RunWith(AndroidJUnit4::class)
class ChatSavingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val database by lazy {
        createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(compose.activity, ScopAiDatabase::class.java),
            Dispatchers.IO,
        )
    }
    private lateinit var latest: ChatState
    private lateinit var navigator: Navigator
    private lateinit var snackbar: SnackbarHostState

    @After fun close() { database.close() }

    private fun show(id: String? = null, storage: ChatRepository? = null) {
        val dao = database.chatDao()
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val nav = remember { FakeNavigator(ChatScreen(id)) }
                val presenter = remember {
                    ChatPresenter(
                        FakeModelRepository(), NoDownloads, MessagesPager(dao),
                        storage ?: DefaultChatRepository(dao), id, nav,
                    )
                }
                GrainAITheme {
                    ContentWithOverlays {
                        val state = presenter.present()
                        val host = LocalSnackbarHostState.current
                        SideEffect { latest = state; navigator = nav; snackbar = host }
                        ChatUi(state, conversationId = id)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun composerSavesWithoutAModelAndOpensCreatedConversation() = runTest {
        show()
        compose.onNodeWithContentDescription("Send message").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Message Local").performTextInput("First message")
        compose.onNodeWithContentDescription("Send message").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { !latest.saving && latest.draft.text.isEmpty() }
        val conversation = DefaultChatRepository(database.chatDao()).observeConversations().first().single()
        compose.runOnIdle { assertEquals(ChatScreen(conversation.id), navigator.peek()) }
        assertEquals(listOf("First message"),
            DefaultChatRepository(database.chatDao()).observeMessages(conversation.id).first().map { it.content })
    }

    @Test fun rapidSendsAppendOnceToTheOpenConversation() = runTest {
        val repository = DefaultChatRepository(database.chatDao())
        val id = repository.saveMessage(null, "First")
        show(id)
        compose.runOnIdle {
            latest.eventSink(ChatEvent.ChangeDraft("Second"))
        }
        compose.runOnIdle {
            latest.eventSink(ChatEvent.Send)
            latest.eventSink(ChatEvent.Send)
        }
        compose.waitUntil(5_000) { !latest.saving && latest.draft.text.isEmpty() }
        assertEquals(listOf("First", "Second"),
            repository.observeMessages(id).first().map { it.content })
        assertEquals(1, repository.observeConversations().first().size)
    }

    @Test fun failedSavePreservesDraftAndAllowsRetry() {
        show("missing")
        compose.runOnIdle { latest.eventSink(ChatEvent.ChangeDraft("Keep this")) }
        compose.runOnIdle { latest.eventSink(ChatEvent.Send) }
        compose.waitUntil(5_000) { snackbar.currentSnackbarData != null && !latest.saving }
        compose.runOnIdle { assertEquals("Keep this", latest.draft.text.toString()) }
        compose.onNodeWithContentDescription("Send message").assertIsEnabled()
    }

    private object NoDownloads : ModelDownloads {
        override suspend fun download(modelId: String) = Unit
        override suspend fun cancel(modelId: String) = Unit
        override suspend fun retry(modelId: String) = Unit
        override suspend fun delete(modelId: String) = Unit
    }
}
