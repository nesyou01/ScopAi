package dev.nesyou.scopai.generationintegration

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nesyou.scopai.MainActivity
import dev.nesyou.scopai.data.chat.repository.DefaultChatRepository
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.chat.model.MessageStatus
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GenerationRetentionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun realRoomReplyContinuesAcrossRecreationAndStopsWithPartialText() = runBlocking {
        val database = createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(compose.activity, ScopAiDatabase::class.java),
            Dispatchers.IO,
        )
        val repository = DefaultChatRepository(database.chatDao())
        val deltas = Channel<String>(Channel.UNLIMITED)
        val inferenceModel = InferenceModel("test", "/test/model.litertlm")
        val coordinator = object : GenerationCoordinator {
            override suspend fun prepareModel(backend: InferenceBackend) = inferenceModel
            override fun generate(inferenceModel: InferenceModel, prompt: String, history: List<InferenceTurn>) = flow<GenerationEvent> {
                emit(GenerationEvent.Started(inferenceModel))
                for (delta in deltas) emit(GenerationEvent.Text(delta))
            }
            override suspend fun unload() = Unit
        }
        val modelRepository = object : ModelRepository {
            override fun getSelectedModel() = flowOf(AiModel(
                "test", "Test", "Test", "", 1, "", null, 1, 4096, "",
                ImmutableList("text-generation"), ImmutableList("cpu"), null, false, "",
            ))
            override fun getModels() = flowOf(ImmutableList<AiModel>())
            override suspend fun selectModel(modelId: String) = Unit
            override suspend fun clearSelectedModel(modelId: String) = Unit
        }
        val downloads = object : ModelDownloads {
            override suspend fun download(modelId: String) = Unit
            override suspend fun cancel(modelId: String) = Unit
            override suspend fun retry(modelId: String) = Unit
            override suspend fun delete(modelId: String) = Unit
        }
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ChatGenerationController(modelRepository, downloads, repository, coordinator, AppDispatchers()) as T
            }
        }
        lateinit var originalController: ChatGenerationController
        lateinit var applicationController: ChatGenerationController
        compose.activityRule.scenario.onActivity { activity ->
            originalController = ViewModelProvider(activity, factory)["test-generation", ChatGenerationController::class.java]
            applicationController = activity.component.chatGenerationController
        }
        var conversationId: String? = null
        try {
            conversationId = originalController.send(null, "A question")
            assertTrue(originalController.state.value.isRunning)
            deltas.send("before rotation")
            withTimeout(5000) {
                repository.observeMessages(conversationId).filter { it.lastOrNull()?.content == "before rotation" }.first()
            }

            compose.activityRule.scenario.recreate()
            compose.activityRule.scenario.onActivity { activity ->
                assertSame(originalController,
                    ViewModelProvider(activity, factory)["test-generation", ChatGenerationController::class.java])
                assertSame(applicationController, activity.component.chatGenerationController)
            }
            deltas.send(" and after")
            withTimeout(5000) {
                repository.observeMessages(conversationId).filter { it.lastOrNull()?.content == "before rotation and after" }.first()
            }
            originalController.stop(conversationId)
            val finalReply = repository.observeMessages(conversationId).first().last()
            assertEquals(MessageStatus.CANCELLED, finalReply.status)
            assertEquals("before rotation and after", finalReply.content)
            assertEquals(2, repository.observeMessages(conversationId).first().size)
        } finally {
            conversationId?.let { originalController.stop(it) }
            deltas.close()
            database.close()
        }
    }
}
