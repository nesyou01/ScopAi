package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch

internal class FakeNativeEngineFactory : NativeEngineFactory {
    val events = CopyOnWriteArrayList<String>()
    val threads = CopyOnWriteArrayList<Thread>()
    val engines = CopyOnWriteArrayList<NativeEngine>()
    val histories = CopyOnWriteArrayList<List<InferenceTurn>>()
    val started = CompletableDeferred<Unit>()
    val cancelled = CompletableDeferred<Unit>()
    val initializing = CompletableDeferred<Unit>()
    var initializationGate: CountDownLatch? = null
    val creatingConversation = CompletableDeferred<Unit>()
    var conversationGate: CountDownLatch? = null
    var failure: String? = null
    var autoComplete = true
    var failInitialization = false
    var error: Throwable? = null
    var chunks = listOf("hello", " world")
    @Volatile var finish: () -> Unit = {}
    private fun record(eventName: String) {
        events.add(eventName)
        threads.add(Thread.currentThread())
    }
    override fun create(inferenceModel: InferenceModel): NativeEngine {
        record("create")
        return object : NativeEngine {
            override fun initialize() {
                record("initialize")
                initializing.complete(Unit)
                initializationGate?.await()
                if (failInitialization) throw IllegalArgumentException("load")
            }
            override fun createConversation(history: List<InferenceTurn>): NativeConversation {
                histories.add(history)
                record("conversation.create")
                creatingConversation.complete(Unit)
                conversationGate?.await()
                if (failure == "create") throw IllegalArgumentException("create")
                return object : NativeConversation {
                    override fun start(prompt: String, onTextDelta: (String) -> Unit, onGenerationComplete: (Throwable?) -> Unit) {
                        record("start")
                        if (failure == "start") throw IllegalArgumentException("start")
                        finish = { onGenerationComplete(error) }
                        chunks.forEach(onTextDelta)
                        started.complete(Unit)
                        if (autoComplete) finish()
                    }
                    override fun cancel() { record("cancel"); cancelled.complete(Unit) }
                    override fun close() { record("conversation.close") }
                }
            }
            override fun close() { record("engine.close") }
        }.also(engines::add)
    }
}
