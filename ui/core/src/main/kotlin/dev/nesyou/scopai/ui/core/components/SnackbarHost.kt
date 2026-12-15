package dev.nesyou.scopai.ui.core.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** Renders the app-owned state, including timeout, motion and accessibility behavior. */
@Composable
fun SnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    snackbar: @Composable (SnackbarData) -> Unit = { AppSnackbar(it) },
) {
    val current = hostState.currentSnackbarData
    val accessibilityManager = LocalAccessibilityManager.current
    val label = stringResource(R.string.snackbar_label)

    LaunchedEffect(current, accessibilityManager) {
        if (current != null) {
            val duration = when (current.visuals.duration) {
                SnackbarDuration.Short -> 4_000L
                SnackbarDuration.Long -> 10_000L
                SnackbarDuration.Indefinite -> Long.MAX_VALUE
            }
            val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = duration,
                containsIcons = true,
                containsText = true,
                containsControls = current.visuals.actionLabel != null || current.visuals.withDismissAction,
            ) ?: duration
            delay(timeout.milliseconds)
            current.dismiss()
        }
    }

    Crossfade(
        targetState = current,
        modifier = modifier,
        animationSpec = tween(150),
        label = "Snackbar",
    ) { data ->
        if (data != null) {
            Box(Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                paneTitle = label
                dismiss { data.dismiss(); true }
            }) {
                snackbar(data)
            }
        }
    }
}
