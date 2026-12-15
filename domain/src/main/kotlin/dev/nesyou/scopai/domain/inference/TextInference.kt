package dev.nesyou.scopai.domain.inference

import kotlinx.coroutines.flow.Flow


/** Text-only inference; no chat storage or history ownership. */
interface TextInference {
    /**
     * Cold stream of text deltas. One collector may generate at a time.
     * Cancelling collection stops native inference and waits for it before releasing the conversation.
     * Each request uses a fresh conversation; the loaded model may be reused.
     */
    fun generate(inferenceModel: InferenceModel, prompt: String): Flow<String>

    /** Waits for active generation, releases the model and worker; safe to call repeatedly. */
    suspend fun unload()
}
