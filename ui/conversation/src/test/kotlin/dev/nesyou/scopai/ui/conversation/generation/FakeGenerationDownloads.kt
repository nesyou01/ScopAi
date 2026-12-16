package dev.nesyou.scopai.ui.conversation.generation

import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads

internal class FakeGenerationDownloads : ModelDownloads {
    var deletedModelId: String? = null
    override suspend fun download(modelId: String) = Unit
    override suspend fun cancel(modelId: String) = Unit
    override suspend fun retry(modelId: String) = Unit
    override suspend fun delete(modelId: String) { deletedModelId = modelId }
}
