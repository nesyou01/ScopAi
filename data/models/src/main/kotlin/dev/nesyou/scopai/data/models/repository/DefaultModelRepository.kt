package dev.nesyou.scopai.data.models.repository

import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.dto.AiModelDto
import dev.nesyou.scopai.data.models.mapper.toDomain
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository

internal class DefaultModelRepository(
    private val modelDataSource: AssetModelDataSource,
) : ModelRepository {
    override suspend fun getModels(): List<AiModel> =
        modelDataSource.getModels().map(AiModelDto::toDomain)
}
