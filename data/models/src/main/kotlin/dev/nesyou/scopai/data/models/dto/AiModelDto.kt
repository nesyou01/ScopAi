package dev.nesyou.scopai.data.models.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class AiModelDto(
    val id: String,
    val name: String,
    val publisher: String,
    val parameterCount: Long,
    val variant: String,
)
