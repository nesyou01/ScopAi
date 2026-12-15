package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.ui.conversation.chat.ChatState
import dev.nesyou.scopai.ui.conversation.chat.ChatUi
import dev.nesyou.scopai.ui.core.components.AppSnackbarProvider
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatPagingUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun persistedMessagesReplaceTheDummyConversation() {
        showMessages(
            listOf(
                Message("a", "chat", 1, MessageRole.ASSISTANT, "A stored answer", MessageStatus.COMPLETE, 0),
                Message("u", "chat", 0, MessageRole.USER, "A stored question", MessageStatus.COMPLETE, 0),
            ),
        )

        compose.onNodeWithText("A stored question").assertIsDisplayed()
        compose.onNodeWithText("A stored answer").assertIsDisplayed()
        compose.onNodeWithText("Help me plan a calmer morning. I have about 30 minutes.").assertDoesNotExist()
        compose.onNodeWithText("Choose AI model").assertDoesNotExist()
        compose.onNodeWithContentDescription("Send message").assertIsDisplayed()
    }

    @Test
    fun pendingAssistantPlaceholderShowsGenerationStatus() {
        showMessages(
            listOf(Message("a", "chat", 1, MessageRole.ASSISTANT, "", MessageStatus.GENERATING, 0)),
        )

        compose.onNodeWithText("Generating…").assertIsDisplayed()
        compose.onNodeWithText("No messages in this conversation yet.").assertDoesNotExist()
    }

    @Test
    fun emptyStoredChatDisplaysAnEmptyState() {
        showMessages(emptyList())

        compose.onNodeWithText("No messages in this conversation yet.").assertIsDisplayed()
        compose.onNodeWithText("Choose AI model").assertDoesNotExist()
    }

    @Test
    fun messageLoadFailureDisplaysRetryWithoutAnEmptyState() {
        showMessages(emptyList(), refresh = LoadState.Error(IllegalStateException("Unavailable")))

        compose.onNodeWithText("Couldn’t load messages.").assertIsDisplayed()
        compose.onAllNodesWithText("Try again")[0].assertIsDisplayed()
        compose.onNodeWithText("No messages in this conversation yet.").assertDoesNotExist()
    }

    private fun showMessages(
        messages: List<Message>,
        refresh: LoadState = LoadState.NotLoading(false),
    ) {
        val pages = MutableStateFlow(
            PagingData.from(
                data = messages,
                sourceLoadStates = LoadStates(
                    refresh = refresh,
                    prepend = LoadState.NotLoading(true),
                    append = LoadState.NotLoading(true),
                ),
            )
        )
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                GrainAITheme {
                    AppSnackbarProvider {
                        ChatUi(ChatState(models = null, messages = pages), conversationId = "chat")
                    }
                }
            }
        }
    }
}
