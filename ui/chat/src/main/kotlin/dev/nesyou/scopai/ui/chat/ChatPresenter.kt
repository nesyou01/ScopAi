package dev.nesyou.scopai.ui.chat

import androidx.compose.runtime.Composable
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.ui.navigation.ChatScreen
import me.tatarka.inject.annotations.Inject

@Inject
class ChatPresenter : Presenter<ChatState> {
    @Composable
    override fun present(): ChatState = ChatState
}

@Inject
class ChatPresenterFactory(
    private val presenter: () -> ChatPresenter,
) : Presenter.Factory {
    override fun create(
        screen: Screen,
        navigator: Navigator,
        context: CircuitContext,
    ): Presenter<*>? = when (screen) {
        ChatScreen -> presenter()
        else -> null
    }
}
