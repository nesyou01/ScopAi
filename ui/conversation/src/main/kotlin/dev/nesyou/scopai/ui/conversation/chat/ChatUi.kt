package dev.nesyou.scopai.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import dev.nesyou.scopai.ui.conversation.chat.ChatEvent
import dev.nesyou.scopai.ui.conversation.chat.ChatState
import dev.nesyou.scopai.ui.conversation.components.AssistantMessage
import dev.nesyou.scopai.ui.conversation.components.MessageComposer
import dev.nesyou.scopai.ui.conversation.components.UserMessage
import dev.nesyou.scopai.ui.conversation.components.WelcomeContent
import dev.nesyou.scopai.ui.core.components.LargeLayout
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.core.theme.ScreenHorizontalPadding
import dev.nesyou.scopai.ui.core.theme.ScreenVerticalPadding
import dev.nesyou.scopai.ui.navigation.ChatScreen
import me.tatarka.inject.annotations.Inject

@Inject
class ChatUiFactory : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        is ChatScreen -> ui<ChatState> { state, modifier ->
            ChatUi(
                state = state,
                modifier = modifier,
                conversationId = screen.conversationId
            )
        }

        else -> null
    }
}

@Composable
fun ChatUi(
    state: ChatState,
    modifier: Modifier = Modifier,
    conversationId: String?
) {
    val draft = rememberTextFieldState()

    Scaffold(
        modifier = modifier
            .testTag("chat-screen")
    ) { padding ->
        LargeLayout(
            modifier = Modifier
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.weight(1F),
            ) {
                if (conversationId == null) {
                    WelcomeContent(
                        onChangeDraft = draft::setTextAndPlaceCursorAtEnd,
                        onChooseModel = { state.eventSink(ChatEvent.ShowModels) },
                        selectedModelName = state.selectedModel?.name,
                    )
                } else {
                    Chat()
                }
            }

            MessageComposer(
                draft = draft,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenHorizontalPadding),
            )
        }
    }
}

@Composable
private fun Chat(
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(ScreenHorizontalPadding, ScreenVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Box(
                modifier = Modifier.fillParentMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                UserMessage(
                    message = "Help me plan a calmer morning. I have about 30 minutes.",
                    modifier = Modifier
                        .fillMaxWidth(0.88f),
                )
            }
        }

        item {
            AssistantMessage(
                message = """
                    Let’s keep it simple. Here’s a little room to breathe:

                    5 min · Ease into the day
                    Drink some water and leave your phone aside.

                    10 min · Get moving
                    Stretch or take a short walk.

                    15 min · Make space
                    Have breakfast and choose one priority.

                    Would you like a version for busy workdays?
                """.trimIndent(),
            )
        }
    }
}


@Preview(showBackground = true, widthDp = 393, heightDp = 660)
@Composable
private fun ChatPreview() {
    GrainAITheme(darkTheme = false) {
        ChatUi(state = ChatState(models = null), conversationId = "morning")
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 660)
@Composable
private fun ChatDarkPreview() {
    GrainAITheme(darkTheme = true) {
        ChatUi(state = ChatState(models = null), conversationId = "morning")
    }
}
