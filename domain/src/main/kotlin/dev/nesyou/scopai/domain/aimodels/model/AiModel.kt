package dev.nesyou.scopai.domain.aimodels.model

data class AiModel(
    val id: String,
    val name: String,
    val publisher: String,
    val parameterCount: Long,
    val variant: String,
)
