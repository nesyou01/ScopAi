package dev.nesyou.scopai.ui.main.main

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import dev.nesyou.scopai.ui.main.components.MainBottomBar
import dev.nesyou.scopai.ui.main.components.MainTopBar
import dev.nesyou.scopai.ui.navigation.MainScreen
import me.tatarka.inject.annotations.Inject

@Inject
class MainUiFactory : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        MainScreen -> ui<MainState> { state, modifier -> MainUi(state, modifier) }
        else -> null
    }
}

@Composable
fun MainUi(state: MainState, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier
            .testTag("main-screen"),
        topBar = {
            MainTopBar(
                onNewChat = { state.eventSink(MainEvent.NewChat) }
            )
        },
        bottomBar = {
            MainBottomBar(
                selectedTabScreen = state.mainScreen,
                onTabClicked = { state.eventSink(MainEvent.ChangeMainScreen(it)) },
            )
        },
    ) { padding ->
        CircuitContent(
            screen = state.mainScreen,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize(),
            onNavEvent = { state.eventSink(MainEvent.OnNavEvent(it)) },
        )
    }
}
