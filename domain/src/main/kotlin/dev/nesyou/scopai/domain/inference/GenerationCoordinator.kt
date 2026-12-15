package dev.nesyou.scopai.domain.inference

import kotlinx.coroutines.flow.Flow


interface GenerationCoordinator {
    /**
     * Captures and validates the selected downloaded model on collection.
     * Rejects overlapping requests. The collector owns lifetime, errors and cancellation.
     * Normal completion means generation finished; partial output may precede an exception.
     */
    fun generate(
        prompt: String,
        backend: InferenceBackend = InferenceBackend.CPU,
    ): Flow<GenerationEvent>

    suspend fun unload()
}
