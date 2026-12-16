package dev.nesyou.scopai.generationui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.chat.ChatEvent
import dev.nesyou.scopai.ui.conversation.chat.ChatState
import dev.nesyou.scopai.ui.conversation.chat.ChatUi
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationState
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatGenerationUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadingCurrentConversationOffersStopAndKeepsDraftEditable() {
        val events = mutableListOf<ChatEvent>()
        showChat(
            generation = ChatGenerationState("chat", "model", isRunning = true, isLoading = true),
            eventSink = events::add,
        )

        compose.onNodeWithText("Loading model…").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send message").assertDoesNotExist()
        compose.onNodeWithText("Next question").performTextInput(" later")
        compose.onNodeWithText("Next question", substring = true)
            .assertTextContains("later", substring = true)
        compose.onNodeWithContentDescription("Stop generating").assertIsEnabled().performClick()
        assertEquals(listOf(ChatEvent.Stop), events)
    }

    @Test
    fun anotherConversationDisablesSendAndDoesNotOfferStop() {
        showChat(generation = ChatGenerationState("another", "model", isRunning = true))

        compose.onNodeWithText("Generating in another conversation…").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send message").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Stop generating").assertDoesNotExist()
    }

    @Test
    fun connectedModelNameReplacesDemoStatus() {
        val model = AiModel(
            id = "model", name = "Local model", publisher = "Publisher", description = "",
            parameterCount = 1, variant = "test", quantization = null, sizeBytes = 1,
            contextLength = null, license = "test", capabilities = ImmutableList(emptyList()),
            supportedBackends = ImmutableList(emptyList()), minLiteRtLmVersion = null,
            requiresAuthentication = false, downloadUrl = "",
        )
        showChat(selectedModel = model)

        compose.onNodeWithText("Local model").assertIsDisplayed()
        compose.onNodeWithText("Demo · no model connected").assertDoesNotExist()
        compose.onNodeWithContentDescription("Send message").assertIsEnabled()
    }

    @Test
    fun onlyNewestFailedReplyOffersRetryAndDispatchesRetry() {
        val events = mutableListOf<ChatEvent>()
        showChat(
            messages = listOf(
                assistant("latest", MessageStatus.FAILED),
                assistant("older", MessageStatus.CANCELLED),
            ),
            eventSink = events::add,
        )

        compose.onAllNodesWithText("Retry reply").assertCountEquals(1)
        compose.onNodeWithText("Retry reply").assertIsEnabled().performClick()
        assertEquals(listOf(ChatEvent.Retry), events)
    }

    @Test
    fun historicalFailureDoesNotOfferRetryAfterNewerReply() {
        showChat(
            messages = listOf(
                assistant("latest", MessageStatus.COMPLETE),
                assistant("older", MessageStatus.FAILED),
            ),
        )

        compose.onNodeWithText("Retry reply").assertDoesNotExist()
    }

    @Test
    fun newestCancelledReplyCannotRetryWhileAnotherConversationRuns() {
        showChat(
            messages = listOf(assistant("latest", MessageStatus.CANCELLED)),
            generation = ChatGenerationState("another", "model", isRunning = true),
        )

        compose.onNodeWithText("Retry reply").assertIsNotEnabled()
    }

    private fun showChat(
        messages: List<Message> = emptyList(),
        generation: ChatGenerationState = ChatGenerationState(),
        selectedModel: AiModel? = null,
        eventSink: (ChatEvent) -> Unit = {},
    ) {
        val pages = MutableStateFlow(
            PagingData.from(
                data = messages,
                sourceLoadStates = LoadStates(
                    refresh = LoadState.NotLoading(false),
                    prepend = LoadState.NotLoading(true),
                    append = LoadState.NotLoading(true),
                ),
            ),
        )
        compose.setContent {
            GrainAITheme {
                ChatUi(
                    state = ChatState(
                        models = selectedModel?.let { ImmutableList(it) },
                        selectedModel = selectedModel,
                        messages = pages,
                        generation = generation,
                        draft = TextFieldState("Next question"),
                        eventSink = eventSink,
                    ),
                    conversationId = "chat",
                )
            }
        }
    }

    private fun assistant(id: String, status: MessageStatus) =
        Message(id, "chat", 1, MessageRole.ASSISTANT, id, status, 0)
}
