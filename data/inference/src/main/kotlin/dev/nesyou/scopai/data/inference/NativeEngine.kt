package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn

internal interface NativeEngine {
    fun initialize()
    fun createConversation(history: List<InferenceTurn>): NativeConversation
    fun close()
}

/** Native calls run on the inference worker; callbacks may arrive on SDK threads. */
internal fun interface NativeEngineFactory {
    fun create(inferenceModel: InferenceModel): NativeEngine
}
