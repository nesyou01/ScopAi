package dev.nesyou.scopai.ui.conversation.generation

import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.flow

internal class FakeChatGenerationCoordinator : GenerationCoordinator {
    var preparedModel = InferenceModel("model", "/models/model.litertlm")
    var requestedModel: InferenceModel? = null
    var requestedHistory = emptyList<InferenceTurn>()
    var unloaded = false
    var failPreparation = false
    val deltas = Channel<String>(Channel.UNLIMITED)
    val cancelled = CompletableDeferred<Unit>()
    override suspend fun prepareModel(backend: InferenceBackend): InferenceModel {
        check(!failPreparation)
        return preparedModel
    }
    override fun generate(inferenceModel: InferenceModel, prompt: String, history: List<InferenceTurn>) = flow<GenerationEvent> {
        requestedModel = inferenceModel
        requestedHistory = history
        emit(GenerationEvent.Started(inferenceModel))
        try {
            for (delta in deltas) emit(GenerationEvent.Text(delta))
        } finally { cancelled.complete(Unit) }
    }
    override suspend fun unload() { unloaded = true }
}
