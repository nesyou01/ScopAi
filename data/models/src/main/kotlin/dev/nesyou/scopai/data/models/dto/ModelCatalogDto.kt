package dev.nesyou.scopai.data.models.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ModelCatalogDto(
    val schemaVersion: Int,
    val models: List<AiModelDto>,
)
