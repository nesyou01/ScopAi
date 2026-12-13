package dev.nesyou.scopai.ui.main

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.navstack.rememberSaveableNavStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.subcircuit.LocalSubCircuit
import com.slack.circuit.subcircuit.SubCircuit
import com.slack.circuitx.gesturenavigation.GestureNavigationDecorationFactory
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.navigation.MainScreen
import me.tatarka.inject.annotations.Inject

@Inject
class AppContent(
    private val circuit: Circuit,
    private val subCircuit: SubCircuit,
) : Content {

    @Composable
    override operator fun invoke() {
        CircuitCompositionLocals(
            circuit = circuit
        ) {
            val navStack = rememberSaveableNavStack(root = MainScreen)
            val navigator = rememberCircuitNavigator(navStack)
            val decoratorFactory = remember { GestureNavigationDecorationFactory() }

            GrainAITheme {
                Surface {
                    CompositionLocalProvider(LocalSubCircuit provides subCircuit) {
                        ContentWithOverlays {
                            NavigableCircuitContent(
                                navigator = navigator,
                                navStack = navStack,
                                decoratorFactory = decoratorFactory,
                            )
                        }
                    }
                }
            }
        }
    }

}
