package dev.nesyou.scopai.data.models.downloads

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class DefaultModelDownloads(
    private val aiModelDao: AiModelDao,
    private val downloadManagerClient: DownloadManagerClient,
    private val modelDownloadFiles: ModelDownloadFiles,
    private val appDispatchers: AppDispatchers,
) : ModelDownloads {
    private val mutex = Mutex()

    override suspend fun download(modelId: String) = locked {
        val model = aiModelDao.get(modelId) ?: return@locked
        if (model.downloadState == DownloadState.NOT_DOWNLOADED)
            start(model)
    }

    override suspend fun retry(modelId: String) = locked {
        val model = aiModelDao.get(modelId) ?: return@locked
        if (model.downloadState != DownloadState.FAILED && model.downloadState != DownloadState.CANCELING) return@locked

        withContext(NonCancellable) {
            if (cleanup(model, downloadManagerClient.query())) {
                aiModelDao.get(modelId)?.let { start(it) }
            }
        }
    }

    override suspend fun cancel(modelId: String) = locked {
        val model = aiModelDao.get(modelId) ?: return@locked
        if (model.downloadState == DownloadState.NOT_DOWNLOADED || model.downloadState == DownloadState.DOWNLOADED) return@locked
        withContext(NonCancellable) {
            cleanup(model, downloadManagerClient.query())
        }
        Unit
    }

    override suspend fun delete(modelId: String) = locked {
        val model = aiModelDao.get(modelId) ?: return@locked
        if (model.downloadState != DownloadState.DOWNLOADED) return@locked
        withContext(NonCancellable) {
            cleanup(model, downloadManagerClient.query())
        }
        Unit
    }

    private suspend fun start(model: AiModelEntity) =
        withContext(NonCancellable) {
            val queued = model.copy(
                downloadState = DownloadState.QUEUED,
                downloadToken = UUID.randomUUID().toString(),
                downloadId = null,
                totalBytes = null,
                localPath = null,
                downloadFailure = null
            )
            if (!save(model, queued))
                return@withContext
            val id = try {
                modelDownloadFiles.prepare()
                val token = checkNotNull(queued.downloadToken)
                val destination = modelDownloadFiles.destination(model.id, token)
                modelDownloadFiles.claim(model.id, token)
                downloadManagerClient.enqueue(model.downloadUrl, model.name, destination)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                save(
                    queued,
                    queued.copy(
                        downloadState = DownloadState.FAILED,
                        downloadFailure = DownloadFailure.CANNOT_START
                    )
                )
                return@withContext
            }
            save(queued, queued.copy(downloadId = id))
        }

    private suspend fun cleanup(model: AiModelEntity, requests: List<SystemDownload>): Boolean {
        val canceling = model.copy(
            downloadState = DownloadState.CANCELING,
            localPath = null,
            downloadFailure = null
        )
        if (!save(model, canceling)) return false
        try {
            if (requests.any {
                    it.url == model.downloadUrl && it.path == null &&
                            (model.downloadId == null || it.id == model.downloadId) &&
                            it.status != TransferStatus.FAILED && it.status != TransferStatus.SUCCESSFUL &&
                            (model.downloadToken == null || !modelDownloadFiles.hasClaim(
                                model.id,
                                model.downloadToken
                            ) || model.downloadId == null)
                }) {
                save(canceling, canceling.copy(downloadFailure = DownloadFailure.CLEANUP_FAILED))
                return false
            }
            ownedRequests(model, requests).forEach { downloadManagerClient.remove(it.id) }
            model.downloadToken?.let { modelDownloadFiles.delete(model.id, it) }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            save(canceling, canceling.copy(downloadFailure = DownloadFailure.CLEANUP_FAILED))
            return false
        }
        return save(
            canceling, canceling.copy(
                downloadState = DownloadState.NOT_DOWNLOADED,
                downloadToken = null,
                downloadId = null,
                totalBytes = null,
                downloadFailure = null
            )
        )
    }

    private fun ownedRequests(
        model: AiModelEntity,
        requests: List<SystemDownload>
    ): List<SystemDownload> {
        val token = model.downloadToken ?: return emptyList()
        val expected = modelDownloadFiles.destination(model.id, token).absolutePath
        val claimed = modelDownloadFiles.hasClaim(model.id, token)
        return requests.filter {
            it.url == model.downloadUrl &&
                    (it.path == expected || (it.path == null && it.id == model.downloadId && claimed))
        }
    }

    private suspend fun save(previous: AiModelEntity, next: AiModelEntity): Boolean =
        aiModelDao.updateDownload(
            previous.id,
            previous.downloadToken,
            previous.downloadState,
            next.downloadState,
            next.downloadToken,
            next.downloadId,
            next.totalBytes,
            next.localPath,
            next.downloadFailure
        ) == 1

    private suspend fun <T> locked(action: suspend () -> T): T = withContext(appDispatchers.io) {
        mutex.withLock { action() }
    }
}
