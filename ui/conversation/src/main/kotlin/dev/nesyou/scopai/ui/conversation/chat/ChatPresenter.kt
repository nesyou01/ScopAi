package dev.nesyou.scopai.ui.conversation.chat

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.cachedIn
import com.slack.circuit.overlay.LocalOverlayHost
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.retained.rememberRetainedSaveable
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsOverlay
import dev.nesyou.scopai.ui.core.components.LocalSnackbarHostState
import dev.nesyou.scopai.ui.navigation.ChatScreen
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Assisted
import me.tatarka.inject.annotations.Inject

@Inject
class ChatPresenter(
    private val modelRepository: ModelRepository,
    private val modelDownloads: ModelDownloads,
    private val messagesPager: MessagesPager,
    private val chatRepository: ChatRepository,
    @Assisted private val conversationId: String?,
    @Assisted private val navigator: Navigator,
) : Presenter<ChatState> {

    @Composable
    override fun present(): ChatState {
        val snackbar = LocalSnackbarHostState.current
        val catalogError = R.string.models_load_error
        val models = remember(modelRepository, snackbar, catalogError) {
            modelRepository.getModels().catch {
                snackbar.showSnackbar(catalogError)
                emit(ImmutableList())
            }
        }.collectAsStateWithLifecycle(initialValue = null)
        val scope = rememberCoroutineScope()
        val draft = rememberRetainedSaveable(conversationId, saver = TextFieldState.Saver) {
            TextFieldState()
        }
        var saving by rememberRetained(conversationId) { mutableStateOf(false) }
        val saveError = R.string.chat_save_error
        val modelError = R.string.model_action_error
        val messages = remember(messagesPager, conversationId, scope) {
            conversationId?.let { messagesPager(it).flow.cachedIn(scope) }
        }
        val selectedModel = remember(modelRepository, snackbar, modelError) {
            modelRepository.getSelectedModel().catch {
                snackbar.showSnackbar(modelError)
                emit(null)
            }
        }.collectAsStateWithLifecycle(initialValue = null)
        val overlayHost = LocalOverlayHost.current

        fun handleEvent(event: ChatEvent) {
            when (event) {
                is ChatEvent.ChangeDraft -> if (!saving) {
                    draft.setTextAndPlaceCursorAtEnd(event.text)
                }

                ChatEvent.Send -> {
                    if (saving || draft.text.isBlank()) return
                    saving = true
                    scope.launch {
                        try {
                            onSend(draft)
                        } catch (_: Exception) {
                            saving = false
                            snackbar.showSnackbar(saveError)
                        } finally {
                            saving = false
                        }
                    }
                }

                ChatEvent.ShowModels -> scope.launch {
                    try {
                        handleModelEvent {
                            overlayHost.show(AiModelsOverlay(models, selectedModel))
                        }
                    } catch (_: Exception) {
                        snackbar.showSnackbar(modelError)
                    }
                }
            }
        }

        return ChatState(
            models = models.value,
            messages = messages,
            selectedModel = selectedModel.value,
            draft = draft,
            saving = saving,
            eventSink = ::handleEvent,
        )
    }

    private suspend fun onSend(draft: TextFieldState) {
        val content = draft.text.toString()

        val id = chatRepository.saveMessage(conversationId, content)
        draft.setTextAndPlaceCursorAtEnd("")
        if (conversationId == null)
            navigator.goTo(ChatScreen(id))

    }

    private suspend fun handleModelEvent(block: suspend () -> AiModelsEvent) {
        when (val result = block()) {
            is AiModelsEvent.Download -> modelDownloads.download(result.modelId)
            is AiModelsEvent.Cancel -> modelDownloads.cancel(result.modelId)
            is AiModelsEvent.Retry -> modelDownloads.retry(result.modelId)
            is AiModelsEvent.Remove -> {
                modelRepository.clearSelectedModel(result.modelId)
                modelDownloads.delete(result.modelId)
            }
            is AiModelsEvent.Use -> modelRepository.selectModel(result.modelId)
            AiModelsEvent.Dismiss -> Unit
        }
    }
}

@Inject
class ChatPresenterFactory(
    private val presenter: (String?, Navigator) -> ChatPresenter,
) : Presenter.Factory {
    override fun create(
        screen: Screen,
        navigator: Navigator,
        context: CircuitContext,
    ): Presenter<*>? = when (screen) {
        is ChatScreen -> presenter(screen.conversationId, navigator)
        else -> null
    }
}
