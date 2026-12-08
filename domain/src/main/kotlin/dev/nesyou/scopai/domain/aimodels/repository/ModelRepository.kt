package dev.nesyou.scopai.domain.aimodels.repository

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.model.ImmutableList

interface ModelRepository {
    /** Reads the bundled catalog. Read and decoding failures are propagated to the caller. */
    suspend fun getModels(): ImmutableList<AiModel>
}
