package dev.nesyou.scopai.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.ui.navigation.ChatScreen
import me.tatarka.inject.annotations.Inject

@Inject
class ChatPresenter(
    private val modelRepository: ModelRepository,
) : Presenter<ChatState> {
    @Composable
    override fun present(): ChatState {
        val models by remember(modelRepository) { modelRepository.getModels() }
            .collectAsStateWithLifecycle(initialValue = null)

        return ChatState(models = models)
    }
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
