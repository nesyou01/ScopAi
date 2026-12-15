package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

internal class FakeModelRepository(initialSelectedModel: AiModel?) : ModelRepository {
    val selected = MutableStateFlow(initialSelectedModel)
    override fun getSelectedModel(): Flow<AiModel?> = selected
    override fun getModels() = flowOf(ImmutableList<AiModel>())
    override suspend fun selectModel(modelId: String) = error("Unused")
    override suspend fun clearSelectedModel(modelId: String) = error("Unused")
}
