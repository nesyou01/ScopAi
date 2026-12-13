package dev.nesyou.scopai.ui.main.main

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.runtime.ui.ui
import com.slack.circuit.subcircuit.SubCircuitContent
import dev.nesyou.scopai.ui.conversation.ChatEvent
import dev.nesyou.scopai.ui.conversation.ChatPresenter
import dev.nesyou.scopai.ui.main.components.MainSidebar
import dev.nesyou.scopai.ui.main.components.MainTopBar
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import dev.nesyou.scopai.ui.navigation.MainScreen
import dev.nesyou.scopai.ui.navigation.SettingsScreen
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Inject

@Inject
class MainUiFactory(
    private val chatPresenter: ChatPresenter,
) : Ui.Factory {
    override fun create(screen: Screen, context: CircuitContext): Ui<*>? = when (screen) {
        MainScreen -> ui<MainState> { state, modifier ->
            val chatState = chatPresenter.present()
            MainUi(
                state = state,
                modifier = modifier,
                downloadedCount = chatState.downloadedCount,
                onModels = { chatState.eventSink(ChatEvent.ShowModels) },
            )
        }

        else -> null
    }
}

@Composable
fun MainUi(
    state: MainState,
    modifier: Modifier = Modifier,
    downloadedCount: Int = 0,
    onModels: () -> Unit = {},
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val closeSidebar: () -> Unit = { scope.launch { drawerState.close() } }
    val newChat: () -> Unit = {
        state.eventSink(MainEvent.NewChat)
        closeSidebar()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier.testTag("main-screen"),
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = RoundedCornerShape(0.dp),
                drawerContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
            ) {
                MainSidebar(
                    isOpen = drawerState.isOpen,
                    downloadedCount = downloadedCount,
                    settingsSelected = state.mainScreen == SettingsScreen,
                    onClose = closeSidebar,
                    onNewChat = newChat,
                    onModels = {
                        scope.launch {
                            drawerState.close()
                            onModels()
                        }
                    },
                    onSettings = {
                        state.eventSink(MainEvent.ChangeMainScreen(SettingsScreen))
                        closeSidebar()
                    },
                ) {
                    SubCircuitContent(
                        screen = HistoryScreen,
                        outerEventSink = {},
                    )
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                MainTopBar(
                    onOpenSidebar = { scope.launch { drawerState.open() } },
                    onNewChat = newChat,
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
}
