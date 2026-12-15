package dev.nesyou.scopai.domain.inference

data class GenerationText(val textDelta: String) : GenerationEvent
