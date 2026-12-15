package dev.nesyou.scopai

import androidx.compose.runtime.Composable
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.overlay.OverlayHost
import com.slack.circuit.overlay.ReadOnlyOverlayApi
import com.slack.circuit.overlay.rememberOverlayHost
import dev.nesyou.scopai.ui.core.components.AppSnackbarProvider

@OptIn(ReadOnlyOverlayApi::class)
@Composable
internal fun SnackbarContentWithOverlays(
    overlayHost: OverlayHost = rememberOverlayHost(),
    content: @Composable () -> Unit,
) {
    AppSnackbarProvider {
        ContentWithOverlays(overlayHost = overlayHost, content = content)
    }
}
