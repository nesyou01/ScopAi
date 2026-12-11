package dev.nesyou.scopai.domain.aimodels.repository

import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import kotlinx.coroutines.flow.Flow

interface DownloadProgressObserver {
    /** Live snapshots keyed by model ID. Collection owns polling; byte counts are never persisted. */
    fun observe(): Flow<Map<String, ModelDownload>>
}
