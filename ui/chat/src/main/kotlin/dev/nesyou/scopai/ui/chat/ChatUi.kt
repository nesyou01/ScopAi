package dev.nesyou.scopai.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import dev.nesyou.scopai.ui.chat.components.AiModelsBottomSheet
import dev.nesyou.scopai.ui.chat.components.MessageComposer
import dev.nesyou.scopai.ui.chat.components.WelcomeContent
import dev.nesyou.scopai.ui.core.components.LargeLayout
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.core.theme.ScreenHorizontalPadding
import dev.nesyou.scopai.ui.navigation.ChatScreen
import me.tatarka.inject.annotations.Inject
import dev.nesyou.scopai.ui.resources.R as SharedR

@Inject
class ChatUiFactory : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        ChatScreen -> ui<ChatState> { state, modifier -> ChatUi(state, modifier) }
        else -> null
    }
}

@Composable
fun ChatUi(
    state: ChatState,
    modifier: Modifier = Modifier,
) {
    val draft = rememberTextFieldState()
    var showModels by rememberSaveable { mutableStateOf(false) }

    if (showModels) {
        AiModelsBottomSheet(
            models = state.models,
            selectedModelId = state.selectedModel?.id,
            onEvent = { event ->
                state.eventSink(event)
                if (event is ChatEvent.UseModel) showModels = false
            },
            onDismissRequest = { showModels = false },
        )
    }

    if (state.downloadActionFailed) {
        AlertDialog(
            onDismissRequest = { state.eventSink(ChatEvent.DismissDownloadError) },
            text = { Text(stringResource(SharedR.string.model_download_action_failed)) },
            confirmButton = {
                TextButton(onClick = { state.eventSink(ChatEvent.DismissDownloadError) }) {
                    Text(stringResource(SharedR.string.close))
                }
            },
        )
    }

    LargeLayout(
        modifier = modifier
            .testTag("chat-screen")
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1F)
                .verticalScroll(rememberScrollState())
                .padding(top = 16.dp, bottom = 8.dp),
        ) {
            WelcomeContent(
                onChangeDraft = draft::setTextAndPlaceCursorAtEnd,
                onChooseModel = { showModels = true },
                selectedModelName = state.selectedModel?.name,
            )
        }

        MessageComposer(
            draft = draft,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenHorizontalPadding),
        )
    }
}


@Preview(showBackground = true, widthDp = 393, heightDp = 660)
@Composable
private fun ChatPreview() {
    GrainAITheme(darkTheme = false) {
        ChatUi(state = ChatState(models = null))
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 660)
@Composable
private fun ChatDarkPreview() {
    GrainAITheme(darkTheme = true) {
        ChatUi(state = ChatState(models = null))
    }
}
