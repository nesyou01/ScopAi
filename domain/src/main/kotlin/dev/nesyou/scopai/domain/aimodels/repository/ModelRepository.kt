package dev.nesyou.scopai.domain.aimodels.repository

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow

interface ModelRepository {
    /** Observes the local catalog. Database failures are propagated to the collector. */
    fun getModels(): Flow<ImmutableList<AiModel>>
}
