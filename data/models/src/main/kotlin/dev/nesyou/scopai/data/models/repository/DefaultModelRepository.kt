package dev.nesyou.scopai.data.models.repository

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.ModelSettingsDataSource
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.data.models.mapper.toDomain
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.repository.DownloadProgressObserver
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

internal class DefaultModelRepository(
    private val aiModelDao: AiModelDao,
    private val downloadProgressObserver: DownloadProgressObserver,
    private val appDispatchers: AppDispatchers,
    private val modelSettingsDataSource: ModelSettingsDataSource,
) : ModelRepository {
    override fun getSelectedModel(): Flow<AiModel?> =
        aiModelDao.getAll()
            .combine(modelSettingsDataSource.data) { models, settings ->
                models.firstOrNull {
                    it.id == settings.selectedModelId && it.downloadState == DownloadState.DOWNLOADED &&
                        !it.localPath.isNullOrBlank()
                }?.toDomain()
            }
            .distinctUntilChanged()
            .flowOn(appDispatchers.io)

    override suspend fun selectModel(modelId: String) = withContext(appDispatchers.io) {
        val model = aiModelDao.get(modelId) ?: return@withContext
        if (model.downloadState != DownloadState.DOWNLOADED || model.localPath.isNullOrBlank()) {
            return@withContext
        }
        modelSettingsDataSource.updateData { it.copy(selectedModelId = modelId) }
        Unit
    }

    override suspend fun clearSelectedModel(modelId: String) {
        modelSettingsDataSource.updateData { settings ->
            if (settings.selectedModelId == modelId) settings.copy(selectedModelId = null) else settings
        }
    }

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
