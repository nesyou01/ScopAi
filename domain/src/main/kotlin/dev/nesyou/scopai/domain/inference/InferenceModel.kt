package dev.nesyou.scopai.domain.inference

data class InferenceModel(
    val modelId: String,
    val modelPath: String,
    val backend: InferenceBackend = InferenceBackend.CPU,
    val contextLength: Int? = null,
)
