package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceRole
import dev.nesyou.scopai.domain.inference.InferenceTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class InferenceContextBudgetTest {
    private val budget = InferenceContextBudget()
    private val model = InferenceModel("one", "/models/one.litertlm", contextLength = 2048)

    @Test fun keepsHistoryInOrderWhenItFits() {
        val history = listOf(
            InferenceTurn(InferenceRole.USER, "First question"),
            InferenceTurn(InferenceRole.ASSISTANT, "First answer"),
            InferenceTurn(InferenceRole.USER, "Second question"),
            InferenceTurn(InferenceRole.ASSISTANT, "Second answer"),
        )
        assertEquals(history, budget.historyFor(model, "Next question", history))
    }

    @Test fun removesOldestCompletePairsWithoutKeepingOrphanedAssistantTurns() {
        val recentHistory = listOf(
            InferenceTurn(InferenceRole.USER, "Recent question"),
            InferenceTurn(InferenceRole.ASSISTANT, "Recent answer"),
        )
        val history = listOf(
            InferenceTurn(InferenceRole.USER, "x".repeat(800)),
            InferenceTurn(InferenceRole.ASSISTANT, "y".repeat(800)),
        ) + recentHistory
        assertEquals(recentHistory, budget.historyFor(model, "Next", history))
    }

    @Test fun rejectsPromptThatCannotFitEvenWithoutHistory() {
        try {
            budget.historyFor(model, "x".repeat(2000), emptyList())
            fail("Expected oversized prompt rejection")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun measuresUtf8BytesAndAppliesDefaultCapacityWithoutMetadata() {
        try {
            budget.historyFor(model.copy(contextLength = null), "界".repeat(500), emptyList())
            fail("Expected UTF-8 input budget rejection")
        } catch (_: IllegalArgumentException) { }
        assertEquals(emptyList<InferenceTurn>(), budget.historyFor(model, "界".repeat(100), emptyList()))
    }

    @Test fun rejectsIncompleteOrMisorderedHistory() {
        for (history in listOf(
            listOf(InferenceTurn(InferenceRole.USER, "Unanswered")),
            listOf(InferenceTurn(InferenceRole.ASSISTANT, "Orphan"), InferenceTurn(InferenceRole.USER, "Wrong order")),
        )) {
            try {
                budget.historyFor(model, "Next", history)
                fail("Expected complete pair validation")
            } catch (_: IllegalArgumentException) { }
        }
    }
}
