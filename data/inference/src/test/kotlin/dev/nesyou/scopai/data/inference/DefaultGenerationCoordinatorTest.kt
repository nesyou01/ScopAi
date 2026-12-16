package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceRole
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DefaultGenerationCoordinatorTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun validatesAndCapturesSelectionPerRequest() = runBlocking {
        val first = model()
        val repository = FakeModelRepository(first)
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        val capturedModel = coordinator.prepareModel()
        repository.selected.value = first.copy(id = "second")
        val events = coordinator.generate(capturedModel, "Hi").toList()
        assertEquals("one", (events.first() as GenerationEvent.Started).inferenceModel.modelId)
        assertEquals(4096, capturedModel.contextLength)
        assertEquals(GenerationEvent.Text("answer"), events.last())
        assertEquals("Hi", inference.prompt)
    }

    @Test fun requestUsesCapturedModelWhenSelectionChangesBeforeCollection() = runBlocking {
        val firstModel = model()
        val repository = FakeModelRepository(firstModel)
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        val request = coordinator.generate(coordinator.prepareModel(), "Hi")
        repository.selected.value = firstModel.copy(id = "second")
        val events = request.toList()
        assertEquals("one", (events.first() as GenerationEvent.Started).inferenceModel.modelId)
    }

    @Test fun rejectsUnavailableOrIncompatibleModelsBeforeCallingRuntime() = runBlocking {
        val valid = model()
        val repository = FakeModelRepository(valid)
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        val invalid = listOf(
            null,
            valid.copy(download = valid.download.copy(status = DownloadStatus.DOWNLOADING)),
            valid.copy(download = valid.download.copy(localPath = null)),
            valid.copy(download = valid.download.copy(localPath = "relative.litertlm")),
            valid.copy(download = valid.download.copy(localPath = folder.root.path)),
            valid.copy(download = valid.download.copy(localPath = folder.newFile().path)),
            valid.copy(download = valid.download.copy(localPath = folder.root.resolve("missing").path)),
            valid.copy(capabilities = ImmutableList("vision")),
            valid.copy(supportedBackends = ImmutableList("gpu")),
            valid.copy(minLiteRtLmVersion = "0.21.0"),
            valid.copy(minLiteRtLmVersion = "1.0.0"),
            valid.copy(minLiteRtLmVersion = "invalid"),
        )
        for (entry in invalid) {
            repository.selected.value = entry
            try { coordinator.generate(coordinator.prepareModel(), "Hi").collect(); fail("Expected rejection: $entry") }
            catch (_: IllegalArgumentException) { }
            catch (_: IllegalStateException) { }
        }
        assertEquals(0, inference.calls)
        repository.selected.value = valid
        coordinator.generate(coordinator.prepareModel(), "Hi").collect()
        assertEquals(1, inference.calls)
    }

    @Test fun comparesVersionsNumericallyAndAllowsUnknownMinimum() = runBlocking {
        val repository = FakeModelRepository(model().copy(minLiteRtLmVersion = "0.9.0"))
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        coordinator.generate(coordinator.prepareModel(), "Hi").collect()
        repository.selected.value = repository.selected.value!!.copy(minLiteRtLmVersion = null)
        coordinator.generate(coordinator.prepareModel(), "Hi").collect()
        assertEquals(2, inference.calls)
    }

    @Test fun rejectsBlankPromptAndUnsupportedGpu() = runBlocking {
        val repository = FakeModelRepository(model().copy(supportedBackends = ImmutableList("cpu")))
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        try { coordinator.generate(coordinator.prepareModel(), " ").collect(); fail("Expected blank prompt rejection") }
        catch (_: IllegalArgumentException) { }
        try { coordinator.generate(coordinator.prepareModel(InferenceBackend.GPU), "Hi").collect(); fail("Expected GPU rejection") }
        catch (_: IllegalArgumentException) { }
        assertEquals(0, inference.calls)
    }

    @Test fun selectionChangeCannotAffectRunningRequestAndOverlapIsRejected() = runBlocking {
        withTimeout(5000) {
            val first = model()
            val repository = FakeModelRepository(first)
            val inference = FakeTextInference().apply { hold = true }
            val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
            val active = launch { coordinator.generate(coordinator.prepareModel(), "Hi").collect() }
            inference.started.await()
            repository.selected.value = first.copy(id = "second")
            repository.models.value = ImmutableList(first, repository.selected.value!!)
            assertEquals(first.id, inference.inferenceModel!!.modelId)
            try { coordinator.generate(coordinator.prepareModel(), "overlap").collect(); fail("Expected busy") }
            catch (_: IllegalStateException) { }
            active.cancelAndJoin()
            inference.hold = false
            coordinator.generate(coordinator.prepareModel(), "again").collect()
            assertEquals("second", inference.inferenceModel!!.modelId)
            coordinator.unload()
            assertTrue(inference.unloaded)
        }
    }

    @Test fun runtimeFailureDoesNotLeaveCoordinatorBusy() = runBlocking {
        val inference = FakeTextInference().apply { fail = true }
        val coordinator = DefaultGenerationCoordinator(FakeModelRepository(model()), inference, "0.20.1", AppDispatchers())
        try { coordinator.generate(coordinator.prepareModel(), "Hi").collect(); fail("Expected error") }
        catch (_: IllegalArgumentException) { }
        inference.fail = false
        coordinator.generate(coordinator.prepareModel(), "again").collect()
        assertEquals(2, inference.calls)
    }

    @Test fun rejectsCapturedArtifactRemovedFromCatalog() = runBlocking {
        val repository = FakeModelRepository(model())
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        val capturedModel = coordinator.prepareModel()
        repository.models.value = ImmutableList()
        try {
            coordinator.generate(capturedModel, "Hi").collect()
            fail("Expected unavailable captured model rejection")
        } catch (_: IllegalStateException) { }
        assertEquals(0, inference.calls)
    }

    @Test fun rejectsCapturedFileDeletedAfterPreparation() = runBlocking {
        val selectedModel = model()
        val repository = FakeModelRepository(selectedModel)
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        val capturedModel = coordinator.prepareModel()
        assertTrue(File(capturedModel.modelPath).delete())
        try {
            coordinator.generate(capturedModel, "Hi").collect()
            fail("Expected deleted artifact rejection")
        } catch (_: IllegalArgumentException) { }
        assertEquals(0, inference.calls)
    }

    @Test fun snapshotsOrderedHistoryBeforeCollection() = runBlocking {
        val repository = FakeModelRepository(model())
        val inference = FakeTextInference()
        val coordinator = DefaultGenerationCoordinator(repository, inference, "0.20.1", AppDispatchers())
        val history = mutableListOf(
            InferenceTurn(InferenceRole.USER, "Earlier question"),
            InferenceTurn(InferenceRole.ASSISTANT, "Earlier answer"),
        )
        val request = coordinator.generate(coordinator.prepareModel(), "Follow-up", history)
        history.clear()
        request.collect()
        assertEquals(listOf(
            InferenceTurn(InferenceRole.USER, "Earlier question"),
            InferenceTurn(InferenceRole.ASSISTANT, "Earlier answer"),
        ), inference.history)
    }

    private fun model(): AiModel {
        val file = folder.newFile("model.litertlm").apply { writeText("weights") }
        return AiModel(
            id = "one", name = "One", publisher = "Publisher", description = "",
            parameterCount = 1, variant = "instruct", quantization = null,
            sizeBytes = file.length(), contextLength = 4096, license = "",
            capabilities = ImmutableList("text-generation"), supportedBackends = ImmutableList("cpu", "gpu"),
            minLiteRtLmVersion = "0.20.1", requiresAuthentication = false, downloadUrl = "",
            download = ModelDownload(status = DownloadStatus.DOWNLOADED, localPath = file.path),
        )
    }


}
