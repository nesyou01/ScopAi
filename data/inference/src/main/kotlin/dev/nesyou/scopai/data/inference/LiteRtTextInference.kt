package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.domain.inference.TextInference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

internal class LiteRtTextInference(
    private val nativeEngineFactory: NativeEngineFactory,
) : TextInference {
    private val mutex = Mutex()
    private var worker: ExecutorCoroutineDispatcher? = null
    private var engine: NativeEngine? = null
    private var loadedModel: InferenceModel? = null

    override fun generate(
        inferenceModel: InferenceModel,
        prompt: String,
        history: List<InferenceTurn>,
    ): Flow<String> {
        val capturedHistory = history.toList()
        return generateCaptured(inferenceModel, prompt, capturedHistory)
    }

    private fun generateCaptured(
        inferenceModel: InferenceModel,
        prompt: String,
        history: List<InferenceTurn>,
    ): Flow<String> = flow {
        val boundedHistory = InferenceContextBudget().historyFor(inferenceModel, prompt, history)
        check(mutex.tryLock()) { "Inference is already running" }
        try {
            val dispatcher = worker ?: Executors.newSingleThreadExecutor { inferenceTask ->
                Thread(inferenceTask, "scopai-inference")
            }.asCoroutineDispatcher().also { worker = it }
            var conversation: NativeConversation? = null
            var started = false
            val completed = CompletableDeferred<Unit>()
            // Native production is capped at 512 output tokens by the adapter. Buffer deltas
            // losslessly without blocking SDK callback threads when collection is slower.
            val chunks = Channel<String>(Channel.UNLIMITED)
            try {
                withContext(dispatcher) {
                    if (loadedModel != inferenceModel) {
                        releaseEngine()
                        val candidate = nativeEngineFactory.create(inferenceModel)
                        candidate.initialize()
                        engine = candidate
                        loadedModel = inferenceModel
                    }
                    currentCoroutineContext().ensureActive()
                    // Assign inside the context: cancellation at withContext's return must
                    // still leave this resource visible to the finally block.
                    conversation = checkNotNull(engine).createConversation(boundedHistory)
                    currentCoroutineContext().ensureActive()
                    conversation.start(
                        prompt = prompt,
                        onTextDelta = { chunks.trySend(it) },
                        onGenerationComplete = { generationError ->
                            completed.complete(Unit)
                            chunks.close(generationError)
                        },
                    )
                    started = true
                }
                for (chunk in chunks) emit(chunk)
            } finally {
                withContext(NonCancellable + dispatcher) {
                    val active = conversation
                    if (active != null) {
                        if (started && !completed.isCompleted) {
                            active.cancel()
                            // Collector cancellation alone doesn't stop the native producer.
                            // Do not close or reuse the engine until its terminal callback.
                            completed.await()
                        }
                        active.close()
                    }
                    chunks.cancel()
                }
            }
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun unload() {
        mutex.withLock {
            val dispatcher = worker ?: return
            try {
                withContext(NonCancellable + dispatcher) { releaseEngine() }
            } finally {
                worker = null
                dispatcher.close()
            }
        }
    }

    private fun releaseEngine() {
        val previous = engine
        engine = null
        loadedModel = null
        previous?.close()
    }
}
