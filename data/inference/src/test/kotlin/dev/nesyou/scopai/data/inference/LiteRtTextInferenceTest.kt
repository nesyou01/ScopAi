package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceRole
import dev.nesyou.scopai.domain.inference.InferenceTurn
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.CountDownLatch

class LiteRtTextInferenceTest {
    private val model = InferenceModel("one", "/models/one.litertlm")

    @Test fun reusesEngineButClosesEveryConversation() = runBlocking {
        val factory = FakeNativeEngineFactory()
        val runtime = LiteRtTextInference(factory)
        try {
            repeat(2) { assertEquals(listOf("hello", " world"), runtime.generate(model, "Hi").toList()) }
            assertEquals(1, factory.engines.size)
            assertEquals(2, factory.events.count { it == "conversation.close" })
        } finally { runtime.unload() }
        assertEquals(1, factory.events.count { it == "engine.close" })
        runtime.unload()
        assertEquals(1, factory.events.count { it == "engine.close" })
        assertEquals(1, factory.threads.distinct().size)
    }

    @Test fun switchesModelOrBackendAndCanReloadAfterUnload() = runBlocking {
        val factory = FakeNativeEngineFactory()
        val runtime = LiteRtTextInference(factory)
        try {
            runtime.generate(model, "Hi").collect()
            runtime.generate(model.copy(backend = InferenceBackend.GPU), "Hi").collect()
            runtime.generate(model.copy(modelId = "two", modelPath = "/models/two.litertlm"), "Hi").collect()
            assertEquals(3, factory.engines.size)
            assertEquals(2, factory.events.count { it == "engine.close" })
            runtime.unload()
            runtime.generate(model, "Hi").collect()
            assertEquals(4, factory.engines.size)
        } finally { runtime.unload() }
    }

    @Test fun cancellationWaitsForNativeCompletionBeforeCloseAndRejectsOverlap() = runBlocking {
        withTimeout(5000) {
            val factory = FakeNativeEngineFactory().apply { autoComplete = false }
            val runtime = LiteRtTextInference(factory)
            val generation = launch { runtime.generate(model, "Hi").collect() }
            factory.started.await()
            try {
                runtime.generate(model, "overlap").collect()
                fail("Expected busy")
            } catch (_: IllegalStateException) { }
            generation.cancel()
            factory.cancelled.await()
            assertFalse(factory.events.contains("conversation.close"))
            val unloading = async { runtime.unload() }
            assertFalse(unloading.isCompleted)
            factory.finish()
            generation.join()
            unloading.await()
            assertEquals(listOf("cancel", "conversation.close", "engine.close"), factory.events.takeLast(3))
        }
    }

    @Test fun failedInitializationIsNotClosedAndNextAttemptWorks() = runBlocking {
        val factory = FakeNativeEngineFactory().apply { failInitialization = true }
        val runtime = LiteRtTextInference(factory)
        try {
            try { runtime.generate(model, "Hi").collect(); fail("Expected failure") }
            catch (_: IllegalArgumentException) { }
            assertFalse(factory.events.contains("engine.close"))
            factory.failInitialization = false
            runtime.generate(model, "Hi").collect()
            assertEquals(2, factory.engines.size)
        } finally { runtime.unload() }
    }

    @Test fun nativeErrorClosesConversationAndAllowsNextRequest() = runBlocking {
        val factory = FakeNativeEngineFactory().apply { error = IllegalArgumentException("native") }
        val runtime = LiteRtTextInference(factory)
        try {
            try { runtime.generate(model, "Hi").collect(); fail("Expected error") }
            catch (_: IllegalArgumentException) { }
            factory.error = null
            runtime.generate(model, "Hi").collect()
            assertEquals(2, factory.events.count { it == "conversation.close" })
        } finally { runtime.unload() }
    }

    @Test fun cancellationDuringInitializationDoesNotStartPromptAndCanUnload() = runBlocking {
        withTimeout(5000) {
            val gate = CountDownLatch(1)
            val factory = FakeNativeEngineFactory().apply { initializationGate = gate }
            val runtime = LiteRtTextInference(factory)
            val generation = launch { runtime.generate(model, "obsolete prompt").collect() }
            try {
                factory.initializing.await()
                generation.cancel()
                gate.countDown()
                generation.join()
                assertFalse("Cancelled load must not send a prompt", factory.events.contains("start"))
            } finally {
                gate.countDown()
                generation.cancelAndJoin()
                runtime.unload()
            }
            assertEquals(1, factory.events.count { it == "engine.close" })
        }
    }

    @Test fun cancellationDuringConversationCreationClosesWithoutSending() = runBlocking {
        withTimeout(5000) {
            val gate = CountDownLatch(1)
            val factory = FakeNativeEngineFactory().apply { conversationGate = gate }
            val runtime = LiteRtTextInference(factory)
            val generation = launch { runtime.generate(model, "obsolete").collect() }
            try {
                factory.creatingConversation.await()
                generation.cancel()
                gate.countDown()
                generation.join()
                assertFalse(factory.events.contains("start"))
                assertEquals(1, factory.events.count { it == "conversation.close" })
            } finally {
                gate.countDown()
                generation.cancelAndJoin()
                runtime.unload()
            }
        }
    }

    @Test fun synchronousCreateOrStartFailureReleasesExclusivityAndResources() = runBlocking {
        for (failureAt in listOf("create", "start")) {
            val factory = FakeNativeEngineFactory().apply { failure = failureAt }
            val runtime = LiteRtTextInference(factory)
            try {
                try { runtime.generate(model, "Hi").collect(); fail("Expected failure") }
                catch (_: IllegalArgumentException) { }
                assertEquals(if (failureAt == "start") 1 else 0,
                    factory.events.count { it == "conversation.close" })
                factory.failure = null
                runtime.generate(model, "again").collect()
                assertEquals(1, factory.engines.size)
            } finally { runtime.unload() }
        }
    }

    @Test fun createsFreshConversationWithNewestCompleteHistoryThatFits() = runBlocking {
        val factory = FakeNativeEngineFactory()
        val runtime = LiteRtTextInference(factory)
        val recentHistory = listOf(
            InferenceTurn(InferenceRole.USER, "Previous question"),
            InferenceTurn(InferenceRole.ASSISTANT, "Previous answer"),
        )
        val history = listOf(
            InferenceTurn(InferenceRole.USER, "x".repeat(800)),
            InferenceTurn(InferenceRole.ASSISTANT, "y".repeat(800)),
        ) + recentHistory
        try {
            runtime.generate(model, "Follow-up", history).collect()
            runtime.generate(model, "Unrelated", emptyList()).collect()
            assertEquals(listOf(recentHistory, emptyList<InferenceTurn>()), factory.histories.toList())
            assertEquals(1, factory.engines.size)
        } finally { runtime.unload() }
    }

    @Test fun rejectsOversizedPromptBeforeLoadingEngine() = runBlocking {
        val factory = FakeNativeEngineFactory()
        val runtime = LiteRtTextInference(factory)
        try {
            try {
                runtime.generate(model, "x".repeat(2048)).collect()
                fail("Expected context budget rejection")
            } catch (_: IllegalArgumentException) { }
            assertEquals(0, factory.engines.size)
            runtime.generate(model, "Smaller prompt").collect()
            assertEquals(1, factory.engines.size)
        } finally { runtime.unload() }
    }

    @Test fun changedContextCapacityRecreatesEngine() = runBlocking {
        val factory = FakeNativeEngineFactory()
        val runtime = LiteRtTextInference(factory)
        try {
            runtime.generate(model.copy(contextLength = 2048), "Hi").collect()
            runtime.generate(model.copy(contextLength = 4096), "Hi").collect()
            assertEquals(2, factory.engines.size)
            assertEquals(1, factory.events.count { it == "engine.close" })
        } finally { runtime.unload() }
    }

    @Test fun slowCollectorLosesNoDeltas() = runBlocking {
        val factory = FakeNativeEngineFactory().apply { chunks = List(1000) { "$it " } }
        val runtime = LiteRtTextInference(factory)
        try {
            val received = runtime.generate(model, "Hi").toList()
            assertEquals(factory.chunks, received)
        } finally { runtime.unload() }
    }


}
