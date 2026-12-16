package dev.nesyou.scopai

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationController
import kotlinx.coroutines.flow.Flow

internal fun createTestChatGenerationController(
    modelRepository: ModelRepository,
    modelDownloads: ModelDownloads,
    chatRepository: ChatRepository,
): ChatGenerationController = ChatGenerationController(
    modelRepository,
    modelDownloads,
    chatRepository,
    object : GenerationCoordinator {
        override suspend fun prepareModel(backend: InferenceBackend): InferenceModel =
            error("This fixture only tests saving and model actions")
        override fun generate(inferenceModel: InferenceModel, prompt: String, history: List<InferenceTurn>): Flow<GenerationEvent> =
            error("This fixture does not generate replies")
        override suspend fun unload() = Unit
    },
    AppDispatchers(),
)
