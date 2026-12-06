package dev.nesyou.scopai.ui.main.main

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.slack.circuit.foundation.NavEvent
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.ui.navigation.ChatScreen

@Stable
data class MainState(
    val mainScreen: Screen = ChatScreen,
    val eventSink: (MainEvent) -> Unit,
) : CircuitUiState

@Immutable
sealed interface MainEvent : CircuitUiEvent {
    data class ChangeMainScreen(val screen: Screen) : MainEvent
    data object NewChat : MainEvent
    data class OnNavEvent(val navEvent: NavEvent) : MainEvent
}
