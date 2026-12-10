package dev.nesyou.scopai.domain.aimodels.model

import dev.nesyou.scopai.domain.model.ImmutableList

data class AiModel(
    val id: String,
    val name: String,
    val publisher: String,
    val description: String,
    val parameterCount: Long,
    val variant: String,
    val quantization: String?,
    val sizeBytes: Long,
    val contextLength: Int?,
    val license: String,
    val capabilities: ImmutableList<String>,
    val supportedBackends: ImmutableList<String>,
    val minLiteRtLmVersion: String?,
    val requiresAuthentication: Boolean,
    val downloadUrl: String,
    val download: ModelDownload = ModelDownload(),
)
