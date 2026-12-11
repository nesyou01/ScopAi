package dev.nesyou.scopai.data.models.local.daos

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.data.models.local.entities.DownloadState
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import kotlinx.coroutines.flow.Flow

@Dao
interface AiModelDao {
    @Query("SELECT * FROM ai_models WHERE id = :id")
    suspend fun get(id: String): AiModelEntity?

    @Query("SELECT * FROM ai_models ORDER BY id")
    fun getAll(): Flow<List<AiModelEntity>>

    @Query("SELECT * FROM ai_models WHERE download_state != 'NOT_DOWNLOADED'")
    suspend fun getDownloads(): List<AiModelEntity>

    @Query("""
        UPDATE ai_models SET download_state = :state, download_token = :token,
            download_id = :requestId, total_bytes = :total,
            local_path = :localPath, download_failure = :failure
        WHERE id = :id AND download_token IS :expectedToken AND download_state = :expectedState
    """)
    suspend fun updateDownload(
        id: String,
        expectedToken: String?,
        expectedState: DownloadState,
        state: DownloadState,
        token: String?,
        requestId: Long?,
        total: Long?,
        localPath: String?,
        failure: DownloadFailure?,
    ): Int

    @Upsert
    suspend fun upsert(model: AiModelEntity)

    @Query("DELETE FROM ai_models WHERE id = :id")
    suspend fun delete(id: String)
}
