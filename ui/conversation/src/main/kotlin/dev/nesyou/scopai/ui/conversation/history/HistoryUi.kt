package dev.nesyou.scopai.ui.conversation.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import dev.nesyou.scopai.ui.conversation.components.HistoryConversationRow
import dev.nesyou.scopai.ui.conversation.components.HistoryRenameDialog
import dev.nesyou.scopai.ui.conversation.components.HistorySearch
import dev.nesyou.scopai.ui.core.components.LargeLayout
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import me.tatarka.inject.annotations.Inject
import dev.nesyou.scopai.ui.resources.R as SharedR

@Inject
class HistoryUiFactory : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        HistoryScreen -> ui<HistoryState> { state, modifier -> HistoryUi(state, modifier) }
        else -> null
    }
}

@Composable
fun HistoryUi(
    state: HistoryState,
    modifier: Modifier = Modifier,
) {
    LargeLayout(
        modifier = modifier
            .testTag("history-screen"),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 32.dp),
        ) {
            item(key = "search") {
                HistorySearch(
                    query = state.query,
                    savedCount = state.savedCount,
                    onQueryChange = { state.eventSink(HistoryEvent.ChangeQuery(it)) },
                )
            }
            items(state.conversations, key = { it.id }) { conversation ->
                HistoryConversationRow(
                    conversation = conversation,
                    expanded = conversation.id == state.expandedId,
                    onMoreClick = { state.eventSink(HistoryEvent.ToggleActions(conversation.id)) },
                    onPin = { state.eventSink(HistoryEvent.TogglePin(conversation.id)) },
                    onRename = { state.eventSink(HistoryEvent.Rename(conversation.id)) },
                    onDelete = { state.eventSink(HistoryEvent.Delete(conversation.id)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (state.conversations.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(
                            if (state.query.isBlank()) SharedR.string.history_empty
                            else SharedR.string.history_no_results
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
        }
    }

    if (state.renamingId != null) {
        HistoryRenameDialog(
            draft = state.renameDraft,
            onDraftChange = { state.eventSink(HistoryEvent.ChangeRenameDraft(it)) },
            onConfirm = { state.eventSink(HistoryEvent.ConfirmRename) },
            onDismiss = { state.eventSink(HistoryEvent.DismissRename) },
        )
    }
}


@Preview(showBackground = true, widthDp = 393, heightDp = 582)
@Composable
private fun HistoryPreview() {
    GrainAITheme(darkTheme = false) {
        Surface {
            val conversations = sampleHistoryConversations()
            HistoryUi(
                state = HistoryState(conversations = conversations, savedCount = conversations.size)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 582)
@Composable
private fun HistoryDarkPreview() {
    GrainAITheme(darkTheme = true) {
        Surface {
            val conversations = sampleHistoryConversations()
            HistoryUi(
                state = HistoryState(conversations = conversations, savedCount = conversations.size)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 603)
@Composable
private fun HistoryExpandedPreview() {
    GrainAITheme(darkTheme = false) {
        Surface {
            val conversations = sampleHistoryConversations()
            HistoryUi(
                state = HistoryState(
                    conversations = conversations,
                    savedCount = conversations.size,
                    expandedId = "morning",
                )
            )
        }
    }
}
