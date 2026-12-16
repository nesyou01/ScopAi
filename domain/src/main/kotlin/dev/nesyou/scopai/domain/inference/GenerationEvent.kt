package dev.nesyou.scopai.domain.inference

sealed interface GenerationEvent {
    /** Selected model captured for this request, before engine loading begins. */
    data class Started(val inferenceModel: InferenceModel) : GenerationEvent
    data class Text(val textDelta: String) : GenerationEvent
}
