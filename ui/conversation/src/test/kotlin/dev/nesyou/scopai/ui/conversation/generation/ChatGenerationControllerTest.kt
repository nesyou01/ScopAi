package dev.nesyou.scopai.ui.conversation.generation

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatGenerationControllerTest {
    private val model = AiModel(
        "model", "Model", "Publisher", "", 1, "instruct", null, 1, 4096, "",
        ImmutableList("text-generation"), ImmutableList("cpu"), null, false, "",
    )

    @Test fun acceptedSendRemainsAvailableWhenOriginatingCallerIsCancelled() = runTest {
        val repository = FakeChatRepository().apply { acceptanceGate = kotlinx.coroutines.CompletableDeferred() }
        val coordinator = FakeChatGenerationCoordinator()
        val controller = ChatGenerationController(FakeGenerationModels().apply { selected.value = model }, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            val sending = launch { controller.send(null, "accepted", sourceId = "origin") }
            runCurrent()
            sending.cancel()
            repository.acceptanceGate!!.complete(Unit)
            runCurrent()
            sending.join()
            assertEquals("origin", controller.acceptedSends.value["origin"]!!.sourceId)
            assertEquals("chat", controller.acceptedSends.value["origin"]!!.conversationId)
            controller.acknowledgeSend(controller.acceptedSends.value["origin"]!!.receiptId)
            assertTrue(controller.acceptedSends.value.isEmpty())
        } finally { controller.shutdown() }
    }

    @Test fun switchingModelsUnloadsPreviousEngineBeforeAcceptingAnotherTurn() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send(null, "first")
            runCurrent()
            controller.stop("chat")
            coordinator.unloaded = false
            coordinator.preparedModel = coordinator.preparedModel.copy(modelId = "other")
            controller.send("chat", "second")
            assertTrue(coordinator.unloaded)
        } finally { controller.shutdown() }
    }

    @Test fun removingCapturedModelDoesNotSilentlyRetryWithDifferentSelection() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send(null, "first")
            runCurrent()
            controller.stop("chat")
            val capturedModel = coordinator.preparedModel
            controller.removeModel(capturedModel.modelId)
            coordinator.preparedModel = capturedModel.copy(modelId = "other")
            controller.retry("chat")
            runCurrent()
            assertEquals(capturedModel, coordinator.requestedModel)
        } finally { controller.shutdown() }
    }

    @Test fun receiptsSurviveOtherSourcesAndDeletionClearsTheirNavigationTargets() = runTest {
        val repository = FakeChatRepository()
        val controller = ChatGenerationController(FakeGenerationModels().apply { selected.value = model }, FakeGenerationDownloads(), repository,
            FakeChatGenerationCoordinator(), AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send(null, "first", sourceId = "first-source")
            runCurrent()
            controller.stop("chat")
            controller.send(null, "second", sourceId = "second-source")
            assertEquals(setOf("first-source", "second-source"), controller.acceptedSends.value.keys)
            controller.acknowledgeSend(controller.acceptedSends.value.getValue("first-source").receiptId)
            assertEquals(setOf("second-source"), controller.acceptedSends.value.keys)
            controller.deleteConversation("chat")
            assertTrue(controller.acceptedSends.value.isEmpty())
        } finally { controller.shutdown() }
    }

    @Test fun rejectsSendWithoutModelAndCreatesNoMessagesOrReceipt() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val controller = ChatGenerationController(FakeGenerationModels(), FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            try {
                controller.send(null, "hello")
                org.junit.Assert.fail("A selected model is required")
            } catch (_: IllegalStateException) { }
            assertTrue(repository.messages.value.isEmpty())
            assertTrue(controller.acceptedSends.value.isEmpty())
            assertFalse(controller.state.value.isRunning)
        } finally { controller.shutdown() }
    }

    @Test fun rejectsAppendingToExistingConversationWithoutModel() = runTest {
        val repository = FakeChatRepository()
        repository.saveMessage(null, "existing")
        val controller = ChatGenerationController(FakeGenerationModels(), FakeGenerationDownloads(), repository,
            FakeChatGenerationCoordinator(), AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            try {
                controller.send("chat", "blocked")
                org.junit.Assert.fail("A selected model is required")
            } catch (_: IllegalStateException) { }
            assertEquals(listOf("existing"), repository.messages.value.map { it.content })
            assertTrue(controller.acceptedSends.value.isEmpty())
        } finally { controller.shutdown() }
    }

    @Test fun streamsBatchesAndFlushesFinalReply() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            assertEquals("chat", controller.send(null, "hello"))
            runCurrent()
            coordinator.deltas.send("one")
            coordinator.deltas.send(" two")
            runCurrent()
            assertEquals("", repository.messages.value.last().content)
            advanceTimeBy(100)
            runCurrent()
            assertEquals("one two", repository.messages.value.last().content)
            coordinator.deltas.send(" three")
            coordinator.deltas.close()
            runCurrent()
            assertEquals("one two three", repository.messages.value.last().content)
            assertEquals(MessageStatus.COMPLETE, repository.messages.value.last().status)
            assertFalse(controller.state.value.isRunning)
        } finally { controller.shutdown() }
    }

    @Test fun stopPreservesPartialTextAndRetryReusesAssistantAndCapturedModel() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send(null, "hello")
            runCurrent()
            coordinator.deltas.send("partial")
            runCurrent()
            controller.stop("chat")
            assertEquals("partial", repository.messages.value.last().content)
            assertEquals(MessageStatus.CANCELLED, repository.messages.value.last().status)
            assertTrue(coordinator.cancelled.isCompleted)
            val originalAssistantId = repository.messages.value.last().id
            val originalModel = coordinator.preparedModel
            coordinator.preparedModel = originalModel.copy(modelId = "other")
            controller.retry("chat")
            runCurrent()
            assertEquals(originalModel, coordinator.requestedModel)
            assertEquals(originalAssistantId, repository.messages.value.last().id)
            assertEquals(2, repository.messages.value.size)
        } finally { controller.shutdown() }
    }

    @Test fun rejectsOverlappingSendsAndFailedPreparationCreatesNoRows() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            coordinator.failPreparation = true
            try { controller.send(null, "hello"); org.junit.Assert.fail("Expected preparation failure") }
            catch (_: IllegalStateException) { }
            assertTrue(repository.messages.value.isEmpty())
            coordinator.failPreparation = false
            controller.send(null, "hello")
            try { controller.send("chat", "duplicate"); org.junit.Assert.fail("Expected busy") }
            catch (_: IllegalStateException) { }
            assertEquals(2, repository.messages.value.size)
        } finally { controller.shutdown() }
    }

    @Test fun saveOnlyAndCancelledTurnsAreExcludedFromHistory() = runTest {
        val repository = FakeChatRepository()
        repository.saveMessage(null, "saved only")
        val failedReply = repository.send("chat", "cancelled question")
        repository.updateReply(failedReply, "partial", MessageStatus.CANCELLED)
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send("chat", "current")
            runCurrent()
            assertTrue(coordinator.requestedHistory.isEmpty())
        } finally { controller.shutdown() }
    }

    @Test fun loadsEarlierCompletedMessagesAsContextExactlyOnce() = runTest {
        val repository = FakeChatRepository()
        val previousReply = repository.send(null, "earlier")
        repository.updateReply(previousReply, "earlier answer", MessageStatus.COMPLETE)
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val controller = ChatGenerationController(models, FakeGenerationDownloads(), repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send("chat", "current")
            runCurrent()
            assertEquals(listOf("earlier", "earlier answer"), coordinator.requestedHistory.map { it.content })
        } finally { controller.shutdown() }
    }

    @Test fun deletionWaitsForCancellationAndModelRemovalUnloadsEngine() = runTest {
        val repository = FakeChatRepository()
        val coordinator = FakeChatGenerationCoordinator()
        val models = FakeGenerationModels().apply { selected.value = model }
        val downloads = FakeGenerationDownloads()
        val controller = ChatGenerationController(models, downloads, repository, coordinator, AppDispatchers(main = StandardTestDispatcher(testScheduler)))
        try {
            controller.send(null, "hello")
            runCurrent()
            controller.removeModel("model")
            assertTrue(coordinator.cancelled.isCompleted)
            assertTrue(coordinator.unloaded)
            assertEquals("model", downloads.deletedModelId)
            controller.deleteConversation("chat")
            assertTrue(repository.deleted)
        } finally { controller.shutdown() }
    }
}
