package dev.nesyou.scopai.ui.conversation.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.ui.conversation.components.AssistantMessage
import dev.nesyou.scopai.ui.conversation.components.MessageComposer
import dev.nesyou.scopai.ui.conversation.components.UserMessage
import dev.nesyou.scopai.ui.conversation.components.WelcomeContent
import dev.nesyou.scopai.ui.core.components.LargeLayout
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.core.theme.ScreenHorizontalPadding
import dev.nesyou.scopai.ui.core.theme.ScreenVerticalPadding
import dev.nesyou.scopai.ui.navigation.ChatScreen
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.flow.MutableStateFlow
import me.tatarka.inject.annotations.Inject

@Inject
class ChatUiFactory : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        is ChatScreen -> ui<ChatState> { state, modifier ->
            ChatUi(
                state = state,
                modifier = modifier,
                conversationId = screen.conversationId,
            )
        }

        else -> null
    }
}

@Composable
fun ChatUi(
    state: ChatState,
    modifier: Modifier = Modifier,
    conversationId: String? = null,
) {
    val draft = key(conversationId) { rememberTextFieldState() }

    Scaffold(
        modifier = modifier.testTag("chat-screen"),
    ) { padding ->
        LargeLayout(
            modifier = Modifier.padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (conversationId == null) {
                    WelcomeContent(
                        onChangeDraft = draft::setTextAndPlaceCursorAtEnd,
                        onChooseModel = { state.eventSink(ChatEvent.ShowModels) },
                        selectedModelName = state.selectedModel?.name,
                    )
                } else {
                    val messages = state.messages
                    if (messages == null) {
                        Text(
                            stringResource(R.string.chat_messages_loading),
                            modifier = Modifier.padding(ScreenHorizontalPadding),
                        )
                    } else {
                        val items = messages.collectAsLazyPagingItems()

                        Chat(items = items)
                    }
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
    items: LazyPagingItems<Message>
) {
    val refresh = items.loadState.refresh
    val loadFailed = refresh is LoadState.Error ||
            items.loadState.append is LoadState.Error ||
            items.loadState.prepend is LoadState.Error

    Column(modifier = modifier.fillMaxSize()) {
        if (
            refresh is LoadState.Loading ||
            items.loadState.append is LoadState.Loading ||
            items.loadState.prepend is LoadState.Loading
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat-messages-loading"),
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("chat-messages"),
            reverseLayout = true,
            contentPadding = PaddingValues(ScreenHorizontalPadding, ScreenVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.Bottom),
        ) {
            items(
                count = items.itemCount,
                key = items.itemKey { it.id },
                contentType = { "message" },
            ) { index ->
                val message = items[index]
                if (message == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp)
                            .testTag("chat-message-placeholder"),
                    ) {
                        Text(
                            stringResource(R.string.chat_messages_loading),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    when (message.role) {
                        MessageRole.USER ->
                            UserMessage(
                                message = message.content
                            )

                        MessageRole.ASSISTANT -> Column {
                            if (message.content.isNotEmpty())
                                AssistantMessage(message = message.content)

                            val statusLabel = when (message.status) {
                                MessageStatus.GENERATING -> R.string.chat_reply_generating
                                MessageStatus.FAILED -> R.string.chat_reply_failed
                                MessageStatus.CANCELLED -> R.string.chat_reply_cancelled
                                MessageStatus.COMPLETE -> null
                            }

                            if (statusLabel != null) {
                                Text(
                                    stringResource(statusLabel),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (message.status == MessageStatus.FAILED) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (items.itemCount == 0 && refresh is LoadState.NotLoading) {
            Text(
                stringResource(R.string.chat_messages_empty),
                modifier = Modifier.padding(ScreenHorizontalPadding),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (loadFailed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.chat_messages_load_error),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = items::retry) {
                    Text(stringResource(R.string.chat_messages_retry))
                }
            }
        }
    }
}

@Composable
private fun ChatPreviewContent(darkTheme: Boolean) {
    val messages = remember {
        MutableStateFlow(
            PagingData.from(
                data = listOf(
                    Message(
                        "assistant", "sample", 1, MessageRole.ASSISTANT,
                        "Let’s keep it simple. Drink some water, stretch, and choose one priority.",
                        MessageStatus.COMPLETE, 0,
                    ),
                    Message(
                        "user", "sample", 0, MessageRole.USER,
                        "Help me plan a calmer morning. I have about 30 minutes.",
                        MessageStatus.COMPLETE, 0,
                    ),
                ),
                sourceLoadStates = LoadStates(
                    refresh = LoadState.NotLoading(false),
                    prepend = LoadState.NotLoading(true),
                    append = LoadState.NotLoading(true),
                ),
            )
        )
    }
    GrainAITheme(darkTheme = darkTheme) {
        ChatUi(
            state = ChatState(models = null, messages = messages),
            conversationId = "sample",
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 660)
@Composable
private fun ChatPreview() {
    ChatPreviewContent(darkTheme = false)
}

@Preview(showBackground = true, widthDp = 393, heightDp = 660)
@Composable
private fun ChatDarkPreview() {
    ChatPreviewContent(darkTheme = true)
}
