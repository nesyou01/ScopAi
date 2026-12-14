package dev.nesyou.scopai.ui.conversation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.slack.circuit.subcircuit.SubScreen
import com.slack.circuit.subcircuit.SubUi
import com.slack.circuit.subcircuit.SubUiFactory
import dev.nesyou.scopai.ui.conversation.components.HistoryConversationRow
import dev.nesyou.scopai.ui.conversation.components.HistorySearch
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import kotlinx.coroutines.flow.MutableStateFlow
import me.tatarka.inject.annotations.Inject
import dev.nesyou.scopai.ui.resources.R as SharedR

@Inject
class HistoryUiFactory : SubUiFactory {
    override fun create(screen: SubScreen<*>): SubUi<*>? = when (screen) {
        HistoryScreen -> SubUi<HistoryState> { state, modifier -> HistoryUi(state, modifier) }
        else -> null
    }
}

@Composable
fun HistoryUi(
    state: HistoryState,
    modifier: Modifier = Modifier,
) {
    val conversations = state.conversations.collectAsLazyPagingItems()
    val refresh = conversations.loadState.refresh

    val loadFailed = refresh is LoadState.Error ||
            conversations.loadState.append is LoadState.Error ||
            conversations.loadState.prepend is LoadState.Error

    Column(modifier = modifier.testTag("history-screen")) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            item(key = "search") {
                HistorySearch(
                    query = state.query,
                    savedCount = conversations.itemCount,
                    onQueryChange = { state.eventSink(HistoryEvent.ChangeQuery(it)) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(SharedR.string.history_recent),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        conversations.itemCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (refresh is LoadState.Loading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history-loading"),
                    )
                }
            }
            if (state.actionFailed) {
                item(key = "action-error") {
                    Text(
                        stringResource(SharedR.string.history_action_error),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { state.eventSink(HistoryEvent.DismissError) }) {
                        Text(stringResource(SharedR.string.history_dismiss_error))
                    }
                }
            }

            items(
                count = conversations.itemCount,
                key = conversations.itemKey { it.id },
                contentType = { "conversation" },
            ) { index ->
                val conversation = conversations[index]
                if (conversation != null) {
                    HistoryConversationRow(
                        conversation = conversation,
                        isPinned = conversation.id in state.pinnedIds,
                        expanded = conversation.id == state.expandedId,
                        onMoreClick = { state.eventSink(HistoryEvent.ToggleActions(conversation.id)) },
                        onPin = { state.eventSink(HistoryEvent.TogglePin(conversation.id)) },
                        onRename = {
                            state.eventSink(
                                HistoryEvent.Rename(
                                    conversation.id,
                                    conversation.title
                                )
                            )
                        },
                        onDelete = { state.eventSink(HistoryEvent.Delete(conversation.id)) },
                        onOpen = { state.eventSink(HistoryEvent.Open(conversation.id)) },
                    )
                }
            }

            if (conversations.itemCount == 0 && refresh is LoadState.NotLoading) {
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
            if (
                conversations.loadState.append is LoadState.Loading ||
                conversations.loadState.prepend is LoadState.Loading
            ) {
                item(key = "loading-page") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (loadFailed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(SharedR.string.history_load_error),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.error,
                )

                TextButton(onClick = conversations::retry) {
                    Text(stringResource(SharedR.string.history_retry))
                }
            }
        }
    }

    if (state.renamingId != null) {
        AlertDialog(
            onDismissRequest = { state.eventSink(HistoryEvent.DismissRename) },
            title = { Text(stringResource(SharedR.string.history_rename_title)) },
            text = {
                Column {
                    if (state.actionFailed) {
                        Text(
                            stringResource(SharedR.string.history_action_error),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    OutlinedTextField(
                        value = state.renameDraft,
                        onValueChange = { state.eventSink(HistoryEvent.ChangeRenameDraft(it)) },
                        label = { Text(stringResource(SharedR.string.history_conversation_title)) },
                        singleLine = true,
                        enabled = !state.savingRename,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { state.eventSink(HistoryEvent.ConfirmRename) },
                    enabled = state.renameDraft.isNotBlank() && !state.savingRename,
                ) {
                    Text(stringResource(SharedR.string.history_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { state.eventSink(HistoryEvent.DismissRename) },
                    enabled = !state.savingRename,
                ) {
                    Text(stringResource(SharedR.string.history_cancel))
                }
            },
        )
    }
}

@Composable
private fun HistoryPreviewContent(darkTheme: Boolean, expandedId: String? = null) {
    val conversations = remember {
        MutableStateFlow(
            PagingData.from(
                data = sampleHistoryConversations(),
                sourceLoadStates = LoadStates(
                    refresh = LoadState.NotLoading(false),
                    prepend = LoadState.NotLoading(true),
                    append = LoadState.NotLoading(true),
                ),
            )
        )
    }
    GrainAITheme(darkTheme = darkTheme) {
        Surface {
            HistoryUi(HistoryState(conversations = conversations, expandedId = expandedId))
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 582)
@Composable
private fun HistoryPreview() {
    HistoryPreviewContent(darkTheme = false)
}

@Preview(showBackground = true, widthDp = 393, heightDp = 582)
@Composable
private fun HistoryDarkPreview() {
    HistoryPreviewContent(darkTheme = true)
}

@Preview(showBackground = true, widthDp = 393, heightDp = 603)
@Composable
private fun HistoryExpandedPreview() {
    HistoryPreviewContent(darkTheme = false, expandedId = "morning")
}
