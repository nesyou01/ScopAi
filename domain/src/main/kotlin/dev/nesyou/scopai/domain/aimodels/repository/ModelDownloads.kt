package dev.nesyou.scopai.domain.aimodels.repository

interface ModelDownloads {
    suspend fun download(modelId: String)
    suspend fun cancel(modelId: String)
    suspend fun retry(modelId: String)
    suspend fun delete(modelId: String)
}
