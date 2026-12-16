package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.domain.inference.TextInference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow

internal class FakeTextInference : TextInference {
    var calls = 0
    var inferenceModel: InferenceModel? = null
    var prompt: String? = null
    var history: List<InferenceTurn> = emptyList()
    var unloaded = false
    var hold = false
    var fail = false
    val started = CompletableDeferred<Unit>()
    override fun generate(inferenceModel: InferenceModel, prompt: String, history: List<InferenceTurn>) = flow {
        calls++
        this@FakeTextInference.inferenceModel = inferenceModel
        this@FakeTextInference.prompt = prompt
        this@FakeTextInference.history = history
        started.complete(Unit)
        if (fail) throw IllegalArgumentException("native")
        if (hold) CompletableDeferred<Unit>().await()
        emit("answer")
    }
    override suspend fun unload() { unloaded = true }
}
