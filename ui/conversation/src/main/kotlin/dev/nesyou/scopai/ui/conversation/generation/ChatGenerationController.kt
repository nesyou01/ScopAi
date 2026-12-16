package dev.nesyou.scopai.ui.conversation.generation

import androidx.lifecycle.ViewModel
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.chat.model.Message
import dev.nesyou.scopai.domain.chat.model.MessageRole
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceRole
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.time.Duration.Companion.milliseconds

/**
 * Activity-retained UI owner. Main-thread dispatch serializes text and state mutations;
 * the native inference layer owns its background worker. No process-death restoration.
 */
class ChatGenerationController(
    private val modelRepository: ModelRepository,
    private val modelDownloads: ModelDownloads,
    private val chatRepository: ChatRepository,
    private val generationCoordinator: GenerationCoordinator,
    appDispatchers: AppDispatchers,
) : ViewModel() {
    private val generationScope = CoroutineScope(SupervisorJob() + appDispatchers.mainImmediate)
    private val commandMutex = Mutex()
    private val mutableState = MutableStateFlow(ChatGenerationState())
    val state = mutableState.asStateFlow()
    private val mutableAcceptedSends = MutableStateFlow<Map<String, ChatSendReceipt>>(emptyMap())
    val acceptedSends = mutableAcceptedSends.asStateFlow()
    private var lastInferenceModel: InferenceModel? = null
    private var generationJob: Job? = null
    private val retryRequests = mutableMapOf<String, ChatGenerationRequest>()
    private var closed = false

    /** Returns after the turn is accepted. Streaming belongs to this retained owner. */
    suspend fun send(conversationId: String?, content: String, sourceId: String? = null): String = commandMutex.withLock {
        checkAvailable()
        check(sourceId == null || sourceId !in acceptedSends.value) { "A send is awaiting acknowledgement" }
        require(content.isNotBlank()) { "A message must contain text" }
        if (modelRepository.getSelectedModel().first() == null) {
            throw ModelNotSelectedException()
        }
        val inferenceModel = generationCoordinator.prepareModel()
        prepareEngine(inferenceModel)
        val history = conversationId?.let { chatRepository.observeMessages(it).first().toHistory() }
            ?: emptyList()
        // Complete the short acceptance transaction and establish its generation owner together.
        withContext(NonCancellable) {
            val pendingReply = chatRepository.send(conversationId, content)
            start(ChatGenerationRequest(pendingReply, inferenceModel, content, history))
            recordAcceptance(sourceId, pendingReply.conversationId, content)
            pendingReply.conversationId
        }
    }

    suspend fun retry(conversationId: String) = commandMutex.withLock {
        checkAvailable()
        val messages = chatRepository.observeMessages(conversationId).first().sortedBy(Message::position)
        val lastReply = checkNotNull(messages.lastOrNull()) { "Conversation has no reply" }
        check(lastReply.role == MessageRole.ASSISTANT &&
            (lastReply.status == MessageStatus.FAILED || lastReply.status == MessageStatus.CANCELLED)) {
            "Only the latest failed or cancelled reply can be retried"
        }
        val userMessage = checkNotNull(messages.lastOrNull {
            it.role == MessageRole.USER && it.position < lastReply.position
        }) { "Reply has no user message" }
        val inferenceModel = retryRequests[conversationId]?.inferenceModel
            ?: generationCoordinator.prepareModel()
        prepareEngine(inferenceModel)
        val history = messages.filter { it.position < userMessage.position }.toHistory()
        withContext(NonCancellable) {
            val pendingReply = chatRepository.retry(conversationId)
            start(ChatGenerationRequest(pendingReply, inferenceModel, userMessage.content, history))
        }
    }

    suspend fun stop(conversationId: String) = commandMutex.withLock {
        stopIfActive(conversationId)
    }

    suspend fun deleteConversation(conversationId: String): Unit = commandMutex.withLock {
        check(!closed)
        stopIfActive(conversationId)
        chatRepository.deleteConversation(conversationId)
        retryRequests.remove(conversationId)
        mutableAcceptedSends.update { receipts -> receipts.filterValues { it.conversationId != conversationId } }
    }

    suspend fun removeModel(modelId: String): Unit = commandMutex.withLock {
        check(!closed)
        if (state.value.isRunning && state.value.modelId == modelId) {
            generationJob?.cancelAndJoin()
        }
        // An idle engine may still hold this model's file.
        if (!state.value.isRunning) generationCoordinator.unload()
        modelRepository.clearSelectedModel(modelId)
        modelDownloads.delete(modelId)
    }

    fun acknowledgeSend(receiptId: String) {
        mutableAcceptedSends.update { receipts -> receipts.filterValues { it.receiptId != receiptId } }
    }

    private fun recordAcceptance(sourceId: String?, conversationId: String, content: String) {
        val receipt = ChatSendReceipt(UUID.randomUUID().toString(), sourceId, conversationId, content)
        mutableAcceptedSends.update { receipts -> receipts + ((sourceId ?: receipt.receiptId) to receipt) }
    }

    private suspend fun prepareEngine(inferenceModel: InferenceModel) {
        if (lastInferenceModel != inferenceModel) {
            generationCoordinator.unload()
            lastInferenceModel = inferenceModel
        }
    }

    fun dismissError() {
        mutableState.update { it.copy(errorMessage = null) }
    }

    private fun checkAvailable() {
        check(!closed) { "Generation controller is closed" }
        check(!state.value.isRunning) { "A reply is already generating" }
    }

    private suspend fun stopIfActive(conversationId: String) {
        if (state.value.isRunning && state.value.conversationId == conversationId) {
            generationJob?.cancelAndJoin()
        }
    }

    private fun start(request: ChatGenerationRequest) {
        retryRequests[request.pendingReply.conversationId] = request
        mutableState.value = ChatGenerationState(
            conversationId = request.pendingReply.conversationId,
            modelId = request.inferenceModel.modelId,
            isRunning = true,
            isLoading = true,
        )
        // Enter the cleanup boundary immediately, including Stop before the first dispatch.
        generationJob = generationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            runGeneration(request)
        }
    }

    private suspend fun runGeneration(request: ChatGenerationRequest) {
        val replyText = StringBuilder()
        var terminalStatus = MessageStatus.COMPLETE
        var errorMessage: Int? = null
        try {
            coroutineScope {
                val persistenceJob = launch {
                    var persistedText = ""
                    while (isActive) {
                        delay(100.milliseconds)
                        val snapshot = replyText.toString()
                        if (snapshot != persistedText) {
                            check(chatRepository.updateReply(request.pendingReply, snapshot)) {
                                "Generation attempt is no longer current"
                            }
                            persistedText = snapshot
                        }
                    }
                }
                try {
                    generationCoordinator.generate(request.inferenceModel, request.prompt, request.history)
                        .collect { event ->
                            when (event) {
                                is GenerationEvent.Started -> Unit
                                is GenerationEvent.Text -> {
                                    replyText.append(event.textDelta)
                                    mutableState.update { it.copy(isLoading = false) }
                                }
                            }
                        }
                } finally {
                    withContext(NonCancellable) { persistenceJob.cancelAndJoin() }
                }
            }
        } catch (cancellation: CancellationException) {
            terminalStatus = MessageStatus.CANCELLED
            throw cancellation
        } catch (error: Exception) {
            Logger.getLogger("ChatGeneration").log(
                Level.SEVERE,
                "Reply generation failed for model ${request.inferenceModel.modelId}",
                error,
            )
            terminalStatus = MessageStatus.FAILED
            errorMessage = R.string.chat_generation_error
        } finally {
            withContext(NonCancellable) {
                try {
                    chatRepository.updateReply(request.pendingReply, replyText.toString(), terminalStatus)
                } catch (_: Exception) {
                    errorMessage = R.string.chat_save_error
                }
                mutableState.update {
                    it.copy(isRunning = false, isLoading = false, errorMessage = errorMessage)
                }
            }
        }
    }

    private fun List<Message>.toHistory(): List<InferenceTurn> {
        val turns = mutableListOf<InferenceTurn>()
        var pendingUser: Message? = null
        for (message in sortedBy(Message::position)) {
            when (message.role) {
                MessageRole.USER -> pendingUser = message.takeIf {
                    it.status == MessageStatus.COMPLETE && it.content.isNotBlank()
                }
                MessageRole.ASSISTANT -> {
                    val userMessage = pendingUser
                    if (userMessage != null && message.status == MessageStatus.COMPLETE &&
                        message.content.isNotBlank()) {
                        turns += InferenceTurn(InferenceRole.USER, userMessage.content)
                        turns += InferenceTurn(InferenceRole.ASSISTANT, message.content)
                    }
                    pendingUser = null
                }
            }
        }
        return turns
    }

    internal suspend fun shutdown() {
        withContext(NonCancellable) {
            commandMutex.withLock {
                if (!closed) {
                    closed = true
                    generationJob?.cancelAndJoin()
                    generationCoordinator.unload()
                    retryRequests.clear()
                }
            }
            generationScope.cancel()
        }
    }

    override fun onCleared() {
        // This owner keeps its own cleanup-capable scope: viewModelScope is already
        // cancelled when onCleared runs, before native cancellation has been awaited.
        generationScope.launch { shutdown() }
    }
}
