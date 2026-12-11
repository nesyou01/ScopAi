package dev.nesyou.scopai.data.models.mapper

import dev.nesyou.scopai.data.models.local.entities.AiModelEntity
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.model.ImmutableList

internal fun AiModelEntity.toDomain(): AiModel = AiModel(
    id = id,
    name = name,
    publisher = publisher,
    description = description,
    parameterCount = parameterCount,
    variant = variant,
    quantization = quantization,
    sizeBytes = sizeBytes,
    contextLength = contextLength,
    license = license,
    capabilities = ImmutableList(capabilities),
    supportedBackends = ImmutableList(supportedBackends),
    minLiteRtLmVersion = minLiteRtLmVersion,
    requiresAuthentication = requiresAuthentication,
    downloadUrl = downloadUrl,
    download = ModelDownload(
        status = DownloadStatus.valueOf(downloadState.name),
        totalBytes = totalBytes,
        localPath = localPath,
        failure = downloadFailure,
    ),
)
