package dev.nesyou.scopai.ui.main.main

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.navstack.rememberSaveableNavStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.subcircuit.SubCircuitContent
import com.slack.circuitx.gesturenavigation.GestureNavigationDecorationFactory
import dev.nesyou.scopai.ui.main.components.MainSidebar
import dev.nesyou.scopai.ui.main.components.MainTopBar
import dev.nesyou.scopai.ui.navigation.ChatScreen
import dev.nesyou.scopai.ui.navigation.HistoryNavigationEvent
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import dev.nesyou.scopai.ui.navigation.SettingsScreen
import kotlinx.coroutines.launch

@Composable
fun MainUi(
    modifier: Modifier = Modifier,
    downloadedCount: Int = 0,
    onModelsSheet: () -> Unit = {},
) {
    val navStack = rememberSaveableNavStack(root = ChatScreen())
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val navigator = rememberCircuitNavigator(navStack, enableBackHandler = drawerState.isClosed)
    val decoratorFactory = remember { GestureNavigationDecorationFactory() }
    val scope = rememberCoroutineScope()
    val closeSidebar: () -> Unit = { scope.launch { drawerState.close() } }
    val newChat: () -> Unit = {
        navigator.resetRoot(ChatScreen())
        closeSidebar()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier.testTag("main-screen"),
        drawerContent = {
            ModalDrawerSheet(
                drawerState = drawerState,
                drawerShape = RectangleShape,
                drawerContainerColor = MaterialTheme.colorScheme.surface,
            ) {
                MainSidebar(
                    isOpen = drawerState.isOpen,
                    downloadedCount = downloadedCount,
                    settingsSelected = navigator.peek() == SettingsScreen,
                    onClose = closeSidebar,
                    onNewChat = newChat,
                    onModels = {
                        scope.launch {
                            drawerState.close()
                            onModelsSheet()
                        }
                    },
                    onSettings = {
                        if (navigator.peek() != SettingsScreen) {
                            navigator.goTo(SettingsScreen)
                        }
                        closeSidebar()
                    },
                ) {
                    SubCircuitContent(
                        screen = HistoryScreen,
                        outerEventSink = { event ->
                            when (event) {
                                is HistoryNavigationEvent.OpenConversation -> {
                                    val screen = navigator.peek()
                                    if (screen is ChatScreen && screen.conversationId != null)
                                        navigator.pop()

                                    navigator.goTo(ChatScreen(event.id))

                                    closeSidebar()
                                }
                            }
                        },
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
            NavigableCircuitContent(
                navigator = navigator,
                navStack = navStack,
                decoratorFactory = decoratorFactory,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .fillMaxSize(),
            )
        }
    }
}
