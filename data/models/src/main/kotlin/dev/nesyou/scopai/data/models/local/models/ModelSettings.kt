package dev.nesyou.scopai.data.models.local.models

import kotlinx.serialization.Serializable

@Serializable
data class ModelSettings(
    val selectedModelId: String? = null,
)
