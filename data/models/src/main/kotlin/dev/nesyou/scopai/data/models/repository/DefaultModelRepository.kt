package dev.nesyou.scopai.data.models.repository

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.mapper.toDomain
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.repository.DownloadProgressObserver
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

internal class DefaultModelRepository(
    private val aiModelDao: AiModelDao,
    private val downloadProgressObserver: DownloadProgressObserver,
    private val appDispatchers: AppDispatchers,
) : ModelRepository {
    override fun getModels(): Flow<ImmutableList<AiModel>> =
        aiModelDao.getAll()
            .combine(downloadProgressObserver.observe()) { entities, progress ->
                ImmutableList(entities.map { entity ->
                    val model = entity.toDomain()
                    val snapshot = progress[model.id]
                    if (snapshot != null && model.download.status.isActive &&
                        model.download.status != DownloadStatus.CANCELING) {
                        model.copy(download = snapshot)
                    } else {
                        model
                    }
                })
            }
            .flowOn(appDispatchers.io)
}
