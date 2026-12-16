package dev.nesyou.scopai.ui.conversation.generation

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

internal class FakeGenerationModels : ModelRepository {
    val selected = MutableStateFlow<AiModel?>(null)
    override fun getSelectedModel() = selected
    override fun getModels() = flowOf(ImmutableList<AiModel>())
    override suspend fun selectModel(modelId: String) = Unit
    override suspend fun clearSelectedModel(modelId: String) { selected.value = null }
}
