package dev.nesyou.scopai.ui.conversation.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.paging.cachedIn
import com.slack.circuit.subcircuit.SubPresenter
import com.slack.circuit.subcircuit.SubPresenterFactory
import com.slack.circuit.subcircuit.SubScreen
import dev.nesyou.scopai.data.chat.paging.ConversationsPager
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationController
import dev.nesyou.scopai.ui.core.components.LocalSnackbarHostState
import dev.nesyou.scopai.ui.navigation.HistoryNavigationEvent
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Inject

@Inject
class HistoryPresenter(
    private val conversationsPager: ConversationsPager,
    private val chatRepository: ChatRepository,
    private val chatGenerationController: ChatGenerationController,
) : SubPresenter<HistoryNavigationEvent, HistoryState> {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Composable
    override fun present(outerEventSink: (HistoryNavigationEvent) -> Unit): HistoryState {
        var query by rememberSaveable { mutableStateOf("") }
        var pinnedIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
        var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
        var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
        var renameDraft by rememberSaveable { mutableStateOf("") }
        val snackbar = LocalSnackbarHostState.current
        val actionError = R.string.history_action_error
        var savingRename by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val conversations = remember {
            snapshotFlow { query.trim() to pinnedIds }
                .flatMapLatest { [search, pins] ->
                    conversationsPager(query = search, pinnedIds = pins).flow
                }
                .cachedIn(scope)
        }

        fun handleEvent(event: HistoryEvent) {
            when (event) {
                is HistoryEvent.Open -> outerEventSink(HistoryNavigationEvent.OpenConversation(event.id))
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
                    renameDraft = event.title
                    renamingId = event.id
                    expandedId = null
                }
                is HistoryEvent.Delete -> {
                    expandedId = null
                    scope.launch {
                        try {
                            chatGenerationController.deleteConversation(event.id)
                            pinnedIds = pinnedIds - event.id
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            snackbar.showSnackbar(actionError)
                        }
                    }
                }
                is HistoryEvent.ChangeRenameDraft -> renameDraft = event.title
                HistoryEvent.ConfirmRename -> {
                    val id = renamingId ?: return
                    val title = renameDraft.trim()
                    if (title.isEmpty() || savingRename) return
                    savingRename = true
                    scope.launch {
                        try {
                            chatRepository.renameConversation(id, title)
                            renamingId = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            savingRename = false
                            snackbar.showSnackbar(actionError)
                        } finally {
                            savingRename = false
                        }
                    }
                }
                HistoryEvent.DismissRename -> if (!savingRename) renamingId = null
            }
        }

        return HistoryState(
            conversations = conversations,
            pinnedIds = pinnedIds,
            query = query,
            expandedId = expandedId,
            renamingId = renamingId,
            renameDraft = renameDraft,
            savingRename = savingRename,
            eventSink = ::handleEvent,
        )
    }
}

@Inject
class HistoryPresenterFactory(
    private val presenter: () -> HistoryPresenter,
) : SubPresenterFactory {
    override fun create(screen: SubScreen<*>): SubPresenter<*, *>? = when (screen) {
        HistoryScreen -> presenter()
        else -> null
    }
}
