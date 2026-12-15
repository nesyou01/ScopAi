package dev.nesyou.scopai.domain.inference

/** Selected model captured for this request, before engine loading begins. */
data class GenerationStarted(val inferenceModel: InferenceModel) : GenerationEvent
