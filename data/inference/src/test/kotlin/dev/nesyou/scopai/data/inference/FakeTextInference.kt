package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.TextInference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow

internal class FakeTextInference : TextInference {
    var calls = 0
    var inferenceModel: InferenceModel? = null
    var prompt: String? = null
    var unloaded = false
    var hold = false
    var fail = false
    val started = CompletableDeferred<Unit>()
    override fun generate(inferenceModel: InferenceModel, prompt: String) = flow {
        calls++
        this@FakeTextInference.inferenceModel = inferenceModel
        this@FakeTextInference.prompt = prompt
        started.complete(Unit)
        if (fail) throw IllegalArgumentException("native")
        if (hold) CompletableDeferred<Unit>().await()
        emit("answer")
    }
    override suspend fun unload() { unloaded = true }
}
