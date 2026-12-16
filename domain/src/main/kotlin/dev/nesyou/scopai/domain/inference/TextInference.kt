package dev.nesyou.scopai.domain.inference

import kotlinx.coroutines.flow.Flow


/** Text-only inference; no chat storage or history ownership. */
interface TextInference {
    /**
     * Cold stream of text deltas. One collector may generate at a time.
     * Cancelling collection stops native inference and waits for it before releasing the conversation.
     * Each request seeds a fresh conversation with completed history; the loaded model may be reused.
     * History may be reduced to fit a conservative input budget; an oversized prompt is rejected.
     */
    fun generate(
        inferenceModel: InferenceModel,
        prompt: String,
        history: List<InferenceTurn> = emptyList(),
    ): Flow<String>

    /** Waits for active generation, releases the model and worker; safe to call repeatedly. */
    suspend fun unload()
}
