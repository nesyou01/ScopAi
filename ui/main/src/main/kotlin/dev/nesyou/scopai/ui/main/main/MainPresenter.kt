package dev.nesyou.scopai.ui.main.main

import androidx.compose.runtime.Composable
import com.slack.circuit.foundation.onNavEvent
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.ui.navigation.MainScreen
import me.tatarka.inject.annotations.Assisted
import me.tatarka.inject.annotations.Inject

@Inject
class MainPresenter(
    @Assisted private val navigator: Navigator,
) : Presenter<MainState> {
    @Composable
    override fun present(): MainState = MainState { event ->
        when (event) {
            is MainEvent.OnNavEvent -> navigator.onNavEvent(event.navEvent)
        }
    }
}

@Inject
class MainPresenterFactory(
    private val presenter: (Navigator) -> MainPresenter,
) : Presenter.Factory {
    override fun create(
        screen: Screen,
        navigator: Navigator,
        context: CircuitContext,
    ): Presenter<*>? = when (screen) {
        MainScreen -> presenter(navigator)
        else -> null
    }
}
