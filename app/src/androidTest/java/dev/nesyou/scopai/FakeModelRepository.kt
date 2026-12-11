package dev.nesyou.scopai

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

internal open class FakeModelRepository(
    initialSelectedModelId: String? = null,
    private val onSelect: (String) -> Unit = {},
) : ModelRepository {
    private val selectedModelId = MutableStateFlow(initialSelectedModelId)

    override fun getModels(): Flow<ImmutableList<AiModel>> = flowOf(ImmutableList())

    override fun getSelectedModel(): Flow<AiModel?> = getModels().combine(selectedModelId) { models, id ->
        models.firstOrNull {
            it.id == id && it.download.status == DownloadStatus.DOWNLOADED &&
                !it.download.localPath.isNullOrBlank()
        }
    }

    override suspend fun selectModel(modelId: String) {
        getModels().first().firstOrNull {
            it.id == modelId && it.download.status == DownloadStatus.DOWNLOADED &&
                !it.download.localPath.isNullOrBlank()
        }?.let {
            selectedModelId.value = it.id
            onSelect(it.id)
        }
    }

    override suspend fun clearSelectedModel(modelId: String) {
        if (selectedModelId.value == modelId) selectedModelId.value = null
    }
}
