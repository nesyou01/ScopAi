package dev.nesyou.scopai.ui.conversation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.slack.circuit.subcircuit.SubScreen
import com.slack.circuit.subcircuit.SubUi
import com.slack.circuit.subcircuit.SubUiFactory
import dev.nesyou.scopai.ui.conversation.components.HistoryConversationRow
import dev.nesyou.scopai.ui.conversation.components.HistorySearch
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.navigation.HistoryScreen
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
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = modifier
    ) {
        item(key = "search") {
            HistorySearch(
                query = state.query,
                savedCount = state.savedCount,
                onQueryChange = { state.eventSink(HistoryEvent.ChangeQuery(it)) },
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp,
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(SharedR.string.history_recent),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    state.conversations.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.conversations, key = { it.id }) { conversation ->
            HistoryConversationRow(
                conversation = conversation,
                selected = conversation.id == "morning",
                expanded = conversation.id == state.expandedId,
                onMoreClick = { state.eventSink(HistoryEvent.ToggleActions(conversation.id)) },
                onPin = { state.eventSink(HistoryEvent.TogglePin(conversation.id)) },
                onRename = { state.eventSink(HistoryEvent.Rename(conversation.id)) },
                onDelete = { state.eventSink(HistoryEvent.Delete(conversation.id)) },
            )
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
