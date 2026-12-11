package dev.nesyou.scopai.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.ui.navigation.ChatScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Inject

@Inject
class ChatPresenter(
    private val modelRepository: ModelRepository,
    private val modelDownloads: ModelDownloads,
) : Presenter<ChatState> {
    @Composable
    override fun present(): ChatState {
        val models by remember { modelRepository.getModels() }
            .collectAsStateWithLifecycle(initialValue = null)
        val scope = rememberCoroutineScope()
        var downloadActionFailed by remember { mutableStateOf(false) }
        var selectedModelId by rememberSaveable { mutableStateOf<String?>(null) }
        val selectedModel = models?.firstOrNull {
            it.id == selectedModelId && it.download.status == DownloadStatus.DOWNLOADED &&
                !it.download.localPath.isNullOrBlank()
        }

        return ChatState(
            models = models,
            downloadActionFailed = downloadActionFailed,
            selectedModel = selectedModel,
            eventSink = { event ->
                if (event == ChatEvent.DismissDownloadError) {
                    downloadActionFailed = false
                } else {
                    scope.launch {
                        downloadActionFailed = false
                        try {
                            when (event) {
                                is ChatEvent.DownloadModel -> modelDownloads.download(event.modelId)
                                is ChatEvent.CancelDownload -> modelDownloads.cancel(event.modelId)
                                is ChatEvent.RetryDownload -> modelDownloads.retry(event.modelId)
                                is ChatEvent.DeleteModel -> {
                                    if (selectedModelId == event.modelId) selectedModelId = null
                                    modelDownloads.delete(event.modelId)
                                }
                                is ChatEvent.UseModel -> {
                                    models?.firstOrNull {
                                        it.id == event.modelId && it.download.status == DownloadStatus.DOWNLOADED &&
                                            !it.download.localPath.isNullOrBlank()
                                    }?.let { selectedModelId = it.id }
                                }
                                ChatEvent.DismissDownloadError -> Unit
                            }
                        } catch (error: Exception) {
                            if (error is CancellationException) throw error
                            downloadActionFailed = true
                        }
                    }
                }
            },
        )
    }
}

@Inject
class ChatPresenterFactory(
    private val presenter: () -> ChatPresenter,
) : Presenter.Factory {
    override fun create(
        screen: Screen,
        navigator: Navigator,
        context: CircuitContext,
    ): Presenter<*>? = when (screen) {
        ChatScreen -> presenter()
        else -> null
    }
}
