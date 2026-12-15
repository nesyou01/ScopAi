package dev.nesyou.scopai.ui.main

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.subcircuit.LocalSubCircuit
import com.slack.circuit.subcircuit.SubCircuit
import dev.nesyou.scopai.ui.core.components.AppSnackbarProvider
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.main.main.MainUi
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
            GrainAITheme {
                AppSnackbarProvider {
                    Surface {
                        CompositionLocalProvider(LocalSubCircuit provides subCircuit) {
                            ContentWithOverlays {
                                MainUi(
                                    downloadedCount = 0,
                                    onModelsSheet = { },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

}
