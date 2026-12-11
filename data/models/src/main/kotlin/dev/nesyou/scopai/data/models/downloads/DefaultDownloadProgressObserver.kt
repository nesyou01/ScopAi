package dev.nesyou.scopai.data.models.downloads

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.aimodels.repository.DownloadProgressObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import me.tatarka.inject.annotations.Inject
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

@Inject
class DefaultDownloadProgressObserver(
    private val aiModelDao: AiModelDao,
    private val downloadManagerClient: DownloadManagerClient,
    private val modelDownloadFiles: ModelDownloadFiles,
    private val appDispatchers: AppDispatchers,
) : DownloadProgressObserver {
    private val activeStates = setOf(DownloadState.QUEUED, DownloadState.DOWNLOADING, DownloadState.PAUSED)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(): Flow<Map<String, ModelDownload>> =
        aiModelDao.getAll()
            .map { models ->
                models.filter { it.downloadState in activeStates && it.downloadId != null && it.downloadToken != null }
            }
            .distinctUntilChanged()
            .flatMapLatest { activeModels ->
                if (activeModels.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    flow {
                        // Clear the previous attempt's transient progress before observing new IDs.
                        emit(emptyMap())
                        while (true) {
                            readProgress(activeModels)?.let { emit(it) }
                            delay(1_000.milliseconds)
                        }
                    }
                }
            }
            .distinctUntilChanged()
            .flowOn(appDispatchers.io)

    private suspend fun readProgress(activeModels: List<AiModelEntity>): Map<String, ModelDownload>? {
        val requests = try {
            downloadManagerClient.query().associateBy { it.id }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            // A service query failure is not a failed transfer. Retain the last snapshot and retry.
            return null
        }
        val snapshots = mutableMapOf<String, ModelDownload>()
        for (expected in activeModels) {
            val model = aiModelDao.get(expected.id) ?: continue
            if (model.downloadToken != expected.downloadToken || model.downloadId != expected.downloadId ||
                model.downloadState !in activeStates) continue
            val token = checkNotNull(model.downloadToken)
            val request = requests[model.downloadId]
            val progress = try {
                if (request != null) {
                    val expectedPath = modelDownloadFiles.destination(model.id, token).absolutePath
                    val owned = request.url == model.downloadUrl &&
                        (request.path == expectedPath || (request.path == null && modelDownloadFiles.hasClaim(model.id, token)))
                    if (!owned) continue
                }
                snapshot(model, request)
            } catch (_: IOException) {
                ModelDownload(status = DownloadStatus.FAILED, failure = DownloadFailure.STORAGE_UNAVAILABLE)
            }
            if (progress.status == DownloadStatus.DOWNLOADED || progress.status == DownloadStatus.FAILED) {
                // Only terminal state is persisted, guarded against cancel/retry of this attempt.
                val updated = aiModelDao.updateDownload(
                    model.id, model.downloadToken, model.downloadState,
                    DownloadState.valueOf(progress.status.name), model.downloadToken, model.downloadId,
                    progress.totalBytes, progress.localPath, progress.failure,
                )
                if (updated == 0) continue
            }
            snapshots[model.id] = progress
        }
        return snapshots
    }

    private fun snapshot(model: AiModelEntity, request: SystemDownload?): ModelDownload {
        if (request == null) {
            return ModelDownload(status = DownloadStatus.FAILED, failure = DownloadFailure.INTERRUPTED)
        }
        val progress = ModelDownload(
            status = when (request.status) {
                TransferStatus.PENDING -> DownloadStatus.QUEUED
                TransferStatus.RUNNING -> DownloadStatus.DOWNLOADING
                TransferStatus.PAUSED -> DownloadStatus.PAUSED
                TransferStatus.SUCCESSFUL -> DownloadStatus.DOWNLOADED
                TransferStatus.FAILED -> DownloadStatus.FAILED
            },
            bytesDownloaded = request.bytes.coerceAtLeast(0),
            totalBytes = request.total?.takeIf { it > 0 },
            failure = if (request.status == TransferStatus.FAILED) request.failure ?: DownloadFailure.NETWORK else null,
        )
        if (request.status != TransferStatus.SUCCESSFUL) return progress
        val completed = modelDownloadFiles.complete(model.id, checkNotNull(model.downloadToken), progress.totalBytes)
        return if (completed == null) {
            progress.copy(status = DownloadStatus.FAILED, failure = DownloadFailure.INVALID_FILE)
        } else {
            progress.copy(bytesDownloaded = completed.length(), localPath = completed.absolutePath)
        }
    }
}
