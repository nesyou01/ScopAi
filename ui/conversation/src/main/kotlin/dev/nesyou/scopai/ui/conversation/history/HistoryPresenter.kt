package dev.nesyou.scopai.ui.conversation.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import me.tatarka.inject.annotations.Inject

@Inject
class HistoryPresenter : Presenter<HistoryState> {
    @Composable
    override fun present(): HistoryState {
        var query by rememberSaveable { mutableStateOf("") }
        var deletedIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
        var pinnedIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
        var titles by rememberSaveable { mutableStateOf<Map<String, String>>(emptyMap()) }
        var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
        var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
        var renameDraft by rememberSaveable { mutableStateOf("") }
        val conversations = sampleHistoryConversations()
            .filterNot { it.id in deletedIds }
            .map {
                it.copy(
                    title = titles[it.id] ?: it.title,
                    isPinned = it.id in pinnedIds,
                )
            }
            .sortedByDescending { it.isPinned }

        fun handleEvent(event: HistoryEvent) {
            when (event) {
                is HistoryEvent.ChangeQuery -> {
                    query = event.query
                    expandedId = null
                }
                is HistoryEvent.ToggleActions -> {
                    expandedId = if (expandedId == event.id) null else event.id
                }
                is HistoryEvent.TogglePin -> {
                    pinnedIds = if (event.id in pinnedIds) pinnedIds - event.id
                    else pinnedIds + event.id
                    expandedId = null
                }
                is HistoryEvent.Rename -> {
                    val conversation = conversations.firstOrNull { it.id == event.id } ?: return
                    renameDraft = conversation.title
                    renamingId = event.id
                    expandedId = null
                }
                is HistoryEvent.Delete -> {
                    deletedIds = deletedIds + event.id
                    expandedId = null
                }
                is HistoryEvent.ChangeRenameDraft -> renameDraft = event.title
                HistoryEvent.ConfirmRename -> {
                    val id = renamingId ?: return
                    val title = renameDraft.trim()
                    if (title.isEmpty()) return
                    titles = titles + (id to title)
                    renamingId = null
                }
                HistoryEvent.DismissRename -> renamingId = null
            }
        }

        return HistoryState(
            conversations = ImmutableList(
                conversations.filter {
                    it.title.contains(query.trim(), ignoreCase = true) ||
                        it.preview.contains(query.trim(), ignoreCase = true)
                }
            ),
            savedCount = conversations.size,
            query = query,
            expandedId = expandedId,
            renamingId = renamingId,
            renameDraft = renameDraft,
            eventSink = ::handleEvent,
        )
    }
}

@Inject
class HistoryPresenterFactory(
    private val presenter: () -> HistoryPresenter,
) : Presenter.Factory {
    override fun create(
        screen: Screen,
        navigator: Navigator,
        context: CircuitContext,
    ): Presenter<*>? = when (screen) {
        HistoryScreen -> presenter()
        else -> null
    }
}
