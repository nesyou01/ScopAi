package dev.nesyou.scopai.ui.main.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import dev.nesyou.scopai.ui.navigation.MainScreen
import me.tatarka.inject.annotations.Inject

@Inject
class MainUiFactory : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        MainScreen -> ui<CircuitUiState> { _, modifier -> MainUi(modifier) }
        else -> null
    }
}

@Composable
fun MainUi(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().testTag("main-screen"))
}
