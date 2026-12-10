package dev.nesyou.scopai.data.models.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import dev.nesyou.scopai.data.models.local.converters.AiModelConverters
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure

@Entity(tableName = "ai_models")
@TypeConverters(AiModelConverters::class)
data class AiModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val publisher: String,
    val description: String,
    @ColumnInfo(name = "parameter_count")
    val parameterCount: Long,
    val variant: String,
    val quantization: String?,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "context_length")
    val contextLength: Int?,
    val license: String,
    val capabilities: List<String>,
    @ColumnInfo(name = "supported_backends")
    val supportedBackends: List<String>,
    @ColumnInfo(name = "min_litert_lm_version")
    val minLiteRtLmVersion: String?,
    @ColumnInfo(name = "requires_authentication")
    val requiresAuthentication: Boolean,
    @ColumnInfo(name = "download_url")
    val downloadUrl: String,
    @ColumnInfo(name = "download_state", defaultValue = "'NOT_DOWNLOADED'")
    val downloadState: DownloadState = DownloadState.NOT_DOWNLOADED,
    @ColumnInfo(name = "local_path", defaultValue = "NULL")
    val localPath: String? = null,
    @ColumnInfo(name = "download_id", defaultValue = "NULL")
    val downloadId: Long? = null,
    @ColumnInfo(name = "download_token", defaultValue = "NULL")
    val downloadToken: String? = null,
    @ColumnInfo(name = "total_bytes", defaultValue = "NULL")
    val totalBytes: Long? = null,
    @ColumnInfo(name = "download_failure", defaultValue = "NULL")
    val downloadFailure: DownloadFailure? = null,
)
