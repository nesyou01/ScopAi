package dev.nesyou.scopai.domain.inference

import kotlinx.coroutines.flow.Flow

interface GenerationCoordinator {
    /** Captures and validates the currently selected downloaded model before request creation. */
    suspend fun prepareModel(backend: InferenceBackend = InferenceBackend.CPU): InferenceModel

    /**
     * Revalidates the captured artifact independently of the current selection on collection.
     * Rejects overlapping requests. The collector owns lifetime, errors and cancellation.
     * Normal completion means generation finished; partial output may precede an exception.
     */
    fun generate(
        inferenceModel: InferenceModel,
        prompt: String,
        history: List<InferenceTurn> = emptyList(),
    ): Flow<GenerationEvent>

    suspend fun unload()
}
