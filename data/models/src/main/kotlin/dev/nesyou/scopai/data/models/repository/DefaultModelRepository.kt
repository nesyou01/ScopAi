package dev.nesyou.scopai.data.models.repository

import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.dto.AiModelDto
import dev.nesyou.scopai.data.models.mapper.toDomain
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList

internal class DefaultModelRepository(
    private val modelDataSource: AssetModelDataSource,
) : ModelRepository {
    override suspend fun getModels(): ImmutableList<AiModel> =
        ImmutableList(modelDataSource.getModels().map(AiModelDto::toDomain))
}
