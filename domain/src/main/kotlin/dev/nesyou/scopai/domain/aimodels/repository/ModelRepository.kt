package dev.nesyou.scopai.domain.aimodels.repository

import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.model.ImmutableList
import kotlinx.coroutines.flow.Flow

interface ModelRepository {
    /** Observes the local catalog. Database failures are propagated to the collector. */
    fun getModels(): Flow<ImmutableList<AiModel>>

    /** Observes the selected downloaded model, or null when unavailable. */
    fun getSelectedModel(): Flow<AiModel?>

    /** Selects a downloaded model with a local file path. */
    suspend fun selectModel(modelId: String)

    /** Clears the selection only if this model is still selected. */
    suspend fun clearSelectedModel(modelId: String)
}
