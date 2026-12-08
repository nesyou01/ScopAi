package dev.nesyou.scopai.data.models.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class AiModelDto(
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
    val capabilities: List<String>,
    val supportedBackends: List<String>,
    val minLiteRtLmVersion: String?,
    val requiresAuthentication: Boolean,
    val downloadUrl: String,
)
