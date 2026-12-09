package dev.nesyou.scopai.data.models.repository

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.mapper.toDomain
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal class DefaultModelRepository(
    private val aiModelDao: AiModelDao,
    private val appDispatcher: AppDispatchers,
) : ModelRepository {
    override fun getModels(): Flow<ImmutableList<AiModel>> =
        aiModelDao.getAll()
            .map { models -> ImmutableList(models.map(AiModelEntity::toDomain)) }
            .flowOn(appDispatcher.io)
}
