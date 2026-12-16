package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceRole
import dev.nesyou.scopai.domain.inference.InferenceTurn

/**
 * Bounds caller input using UTF-8 bytes, not an exact tokenizer count.
 * The engine's maxNumTokens remains the hard token limit: model templates can vary.
 */
internal class InferenceContextBudget {
    fun historyFor(
        inferenceModel: InferenceModel,
        prompt: String,
        history: List<InferenceTurn>,
    ): List<InferenceTurn> {
        require(prompt.isNotBlank()) { "A prompt must contain text" }
        val contextLength = inferenceModel.contextLength ?: DEFAULT_CONTEXT_LENGTH
        val inputBudget = contextLength.toLong() - MAX_OUTPUT_TOKENS - TEMPLATE_MARGIN
        var remainingBudget = inputBudget - inputCost(prompt)
        require(remainingBudget >= 0) { "Prompt is too large for this model's context" }
        require(history.size % 2 == 0) { "History must contain complete user and assistant exchanges" }
        history.forEachIndexed { index, turn ->
            val expectedRole = if (index % 2 == 0) InferenceRole.USER else InferenceRole.ASSISTANT
            require(turn.role == expectedRole && turn.content.isNotBlank()) {
                "History must contain nonempty, alternating user and assistant turns"
            }
        }
        var firstRetainedIndex = history.size
        for (userIndex in history.size - 2 downTo 0 step 2) {
            val exchangeCost = inputCost(history[userIndex].content) + inputCost(history[userIndex + 1].content)
            if (exchangeCost > remainingBudget) break
            remainingBudget -= exchangeCost
            firstRetainedIndex = userIndex
        }
        return history.drop(firstRetainedIndex)
    }

    private fun inputCost(content: String): Long = content.toByteArray(Charsets.UTF_8).size.toLong() + TURN_MARGIN

    companion object {
        const val DEFAULT_CONTEXT_LENGTH = 2048
        const val MAX_OUTPUT_TOKENS = 512
        private const val TEMPLATE_MARGIN = 256
        private const val TURN_MARGIN = 64
    }
}
