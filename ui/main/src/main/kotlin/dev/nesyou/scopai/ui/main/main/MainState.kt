package dev.nesyou.scopai.ui.main.main

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.slack.circuit.foundation.NavEvent
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

@Stable
data class MainState(
    val eventSink: (MainEvent) -> Unit,
) : CircuitUiState

@Immutable
sealed interface MainEvent : CircuitUiEvent {
    data class OnNavEvent(val navEvent: NavEvent) : MainEvent
}
