package dev.nesyou.scopai.data.models.mapper

import dev.nesyou.scopai.data.models.dto.AiModelDto
import dev.nesyou.scopai.domain.aimodels.model.AiModel

internal fun AiModelDto.toDomain(): AiModel = AiModel(
    id = id,
    name = name,
    publisher = publisher,
    parameterCount = parameterCount,
    variant = variant,
)
