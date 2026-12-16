package dev.nesyou.scopai.ui.conversation.chat

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.cachedIn
import com.slack.circuit.overlay.LocalOverlayHost
import com.slack.circuit.overlay.OverlayHost
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.retained.rememberRetainedSaveable
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationController
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationState
import dev.nesyou.scopai.ui.conversation.generation.ChatSendReceipt
import dev.nesyou.scopai.ui.conversation.generation.ModelNotSelectedException
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsOverlay
import dev.nesyou.scopai.ui.core.components.LocalSnackbarHostState
import dev.nesyou.scopai.ui.core.components.SnackbarHostState
import dev.nesyou.scopai.ui.navigation.ChatScreen
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Assisted
import me.tatarka.inject.annotations.Inject
import java.util.UUID

@Inject
class ChatPresenter(
    private val modelRepository: ModelRepository,
    private val modelDownloads: ModelDownloads,
    private val messagesPager: MessagesPager,
    private val chatGenerationController: ChatGenerationController,
    @Assisted private val conversationId: String?,
    @Assisted private val navigator: Navigator,
) : Presenter<ChatState> {

    @Composable
    override fun present(): ChatState {
        val snackbar = LocalSnackbarHostState.current
        val models = remember { modelRepository.getModels() }
            .collectAsStateWithLifecycle(initialValue = null)
        val scope = rememberCoroutineScope()
        val generation by chatGenerationController.state.collectAsStateWithLifecycle()
        val draft = rememberRetainedSaveable(conversationId, saver = TextFieldState.Saver) {
            TextFieldState()
        }
        val sourceId = rememberRetainedSaveable(conversationId) { UUID.randomUUID().toString() }
        val acceptedSends by chatGenerationController.acceptedSends.collectAsStateWithLifecycle()
        val acceptedSend = acceptedSends[sourceId]
        var saving by rememberRetained(conversationId) { mutableStateOf(false) }
        val messages = remember(messagesPager, conversationId, scope) {
            conversationId?.let { messagesPager(it).flow.cachedIn(scope) }
        }
        val selectedModel = remember { modelRepository.getSelectedModel() }
            .collectAsStateWithLifecycle(initialValue = null)
        val overlayHost = LocalOverlayHost.current


        LaunchedEffect(conversationId, generation.conversationId, generation.errorMessage) {
            showGenerationError(generation, scope, snackbar)
        }

        LaunchedEffect(sourceId, acceptedSend?.receiptId) {
            handleAcceptedSend(acceptedSend, draft, sourceId)
        }

        fun handleEvent(event: ChatEvent) {
            when (event) {
                is ChatEvent.ChangeDraft -> if (!saving) {
                    draft.setTextAndPlaceCursorAtEnd(event.text)
                }

                ChatEvent.Send -> {
                    if (saving || generation.isRunning || draft.text.isBlank()) return
                    if (selectedModel.value == null) {
                        scope.launch { snackbar.showSnackbar(R.string.chat_model_required) }
                        return
                    }
                    saving = true
                    scope.launch {
                        sendMessage(draft.text.toString(), sourceId, snackbar) { saving = it }
                    }
                }

                ChatEvent.Stop -> {
                    val id = conversationId ?: return
                    scope.launch {
                        stopGeneration(id, snackbar)
                    }
                }

                ChatEvent.Retry -> {
                    val id = conversationId ?: return
                    if (saving || generation.isRunning) return
                    saving = true
                    scope.launch {
                        retryReply(id, snackbar) { saving = it }
                    }
                }

                ChatEvent.ShowModels -> scope.launch {
                    showModels(models, selectedModel, overlayHost, snackbar)
                }
            }
        }

        return ChatState(
            models = models.value,
            messages = messages,
            selectedModel = selectedModel.value,
            draft = draft,
            saving = saving,
            generation = generation,
            eventSink = ::handleEvent,
        )
    }

    private fun showGenerationError(
        generationState: ChatGenerationState,
        coroutineScope: CoroutineScope,
        snackbarHostState: SnackbarHostState,
    ) {
        val errorMessage = generationState.errorMessage
        if (generationState.conversationId == conversationId && errorMessage != null) {
            chatGenerationController.dismissError()
            coroutineScope.launch { snackbarHostState.showSnackbar(errorMessage) }
        }
    }

    private fun handleAcceptedSend(
        receipt: ChatSendReceipt?,
        draft: TextFieldState,
        sourceId: String,
    ) {
        if (receipt == null || receipt.sourceId != sourceId) return
        if (draft.text.toString() == receipt.content) draft.setTextAndPlaceCursorAtEnd("")
        if (conversationId == null) navigator.goTo(ChatScreen(receipt.conversationId))
        chatGenerationController.acknowledgeSend(receipt.receiptId)
    }

    private suspend fun sendMessage(
        content: String,
        sourceId: String,
        snackbarHostState: SnackbarHostState,
        onSavingChanged: (Boolean) -> Unit,
    ) {
        try {
            chatGenerationController.send(conversationId, content, sourceId)
        } catch (_: ModelNotSelectedException) {
            onSavingChanged(false)
            snackbarHostState.showSnackbar(R.string.chat_model_required)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            onSavingChanged(false)
            snackbarHostState.showSnackbar(R.string.chat_save_error)
        } finally {
            onSavingChanged(false)
        }
    }

    private suspend fun stopGeneration(
        conversationId: String,
        snackbarHostState: SnackbarHostState,
    ) {
        try {
            chatGenerationController.stop(conversationId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            snackbarHostState.showSnackbar(R.string.chat_generation_error)
        }
    }

    private suspend fun retryReply(
        conversationId: String,
        snackbarHostState: SnackbarHostState,
        onSavingChanged: (Boolean) -> Unit,
    ) {
        try {
            chatGenerationController.retry(conversationId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            onSavingChanged(false)
            snackbarHostState.showSnackbar(R.string.chat_generation_error)
        } finally {
            onSavingChanged(false)
        }
    }

    private suspend fun showModels(
        models: State<ImmutableList<AiModel>?>,
        selectedModel: State<AiModel?>,
        overlayHost: OverlayHost,
        snackbarHostState: SnackbarHostState,
    ) {
        try {
            handleModelEvent { overlayHost.show(AiModelsOverlay(models, selectedModel)) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            snackbarHostState.showSnackbar(R.string.model_action_error)
        }
    }

    private suspend fun handleModelEvent(block: suspend () -> AiModelsEvent) {
        when (val result = block()) {
            is AiModelsEvent.Download -> modelDownloads.download(result.modelId)
            is AiModelsEvent.Cancel -> modelDownloads.cancel(result.modelId)
            is AiModelsEvent.Retry -> modelDownloads.retry(result.modelId)
            is AiModelsEvent.Remove -> chatGenerationController.removeModel(result.modelId)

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
