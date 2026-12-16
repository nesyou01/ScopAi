package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeModelRepository(initialSelectedModel: AiModel?) : ModelRepository {
    val selected = MutableStateFlow(initialSelectedModel)
    val models = MutableStateFlow(ImmutableList(listOfNotNull(initialSelectedModel)))
    override fun getSelectedModel(): Flow<AiModel?> = selected
    override fun getModels(): Flow<ImmutableList<AiModel>> = models
    override suspend fun selectModel(modelId: String) = error("Unused")
    override suspend fun clearSelectedModel(modelId: String) = error("Unused")
}
