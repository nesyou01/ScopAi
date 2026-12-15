package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel

/** Native calls run on the inference worker; callbacks may arrive on SDK threads. */
internal fun interface NativeEngineFactory {
    fun create(inferenceModel: InferenceModel): NativeEngine
}

