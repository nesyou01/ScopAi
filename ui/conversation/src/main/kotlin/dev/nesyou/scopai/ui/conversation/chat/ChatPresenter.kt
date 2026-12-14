package dev.nesyou.scopai.ui.conversation.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.cachedIn
import com.slack.circuit.overlay.LocalOverlayHost
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsOverlay
import dev.nesyou.scopai.ui.navigation.ChatScreen
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Assisted
import me.tatarka.inject.annotations.Inject

@Inject
class ChatPresenter(
    private val modelRepository: ModelRepository,
    private val modelDownloads: ModelDownloads,
    private val messagesPager: MessagesPager,
    @Assisted private val conversationId: String?,
) : Presenter<ChatState> {

    @Composable
    override fun present(): ChatState {
        val models = remember { modelRepository.getModels() }
            .collectAsStateWithLifecycle(initialValue = null)
        val scope = rememberCoroutineScope()
        val messages = remember(messagesPager, conversationId, scope) {
            conversationId?.let { messagesPager(it).flow.cachedIn(scope) }
        }
        val selectedModel = remember { modelRepository.getSelectedModel() }
            .collectAsStateWithLifecycle(initialValue = null)
        val overlayHost = LocalOverlayHost.current

        fun handleEvent(event: ChatEvent) {

            scope.launch {
                when (event) {
                    ChatEvent.ShowModels ->
                        handleModelEvent {
                            overlayHost.show(AiModelsOverlay(models, selectedModel))
                        }
                }

            }
        }

        return ChatState(
            models = models.value,
            messages = messages,
            selectedModel = selectedModel.value,
            eventSink = ::handleEvent,
        )
    }

    private suspend fun handleModelEvent(block: suspend () -> AiModelsEvent) {
        try {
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
        } catch (_: Exception) {

        }
    }
}

@Inject
class ChatPresenterFactory(
    private val presenter: (String?) -> ChatPresenter,
) : Presenter.Factory {
    override fun create(
        screen: Screen,
        navigator: Navigator,
        context: CircuitContext,
    ): Presenter<*>? = when (screen) {
        is ChatScreen -> presenter(screen.conversationId)
        else -> null
    }
}
