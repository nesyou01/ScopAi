package dev.nesyou.scopai.ui.navigation

import com.slack.circuit.subcircuit.SubCircuitOuterEvent
import com.slack.circuit.subcircuit.SubScreen

data object HistoryScreen : SubScreen<HistoryNavigationEvent>

sealed interface HistoryNavigationEvent : SubCircuitOuterEvent {
    data class OpenConversation(val id: String) : HistoryNavigationEvent
}
