package dev.nesyou.scopai.ui.core.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Shows the newest message, dismissing any message it replaces. */
@Stable
class SnackbarHostState {
    var currentSnackbarData: SnackbarData? by mutableStateOf(null)
        private set

    suspend fun showSnackbar(
        @StringRes message: Int,
        @StringRes actionLabel: Int? = null,
        withDismissAction: Boolean = false,
        duration: SnackbarDuration =
            if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Indefinite,
    ): SnackbarResult =
        showSnackbar(Visuals(message, actionLabel, withDismissAction, duration))

    /** Replaces the visible message and suspends until this message finishes. */
    suspend fun showSnackbar(visuals: SnackbarVisuals): SnackbarResult {
        var data: SnackbarDataImpl? = null
        try {
            return suspendCancellableCoroutine { continuation ->
                val replacement = SnackbarDataImpl(visuals, continuation)
                data = replacement
                val previous = currentSnackbarData
                currentSnackbarData = replacement
                previous?.dismiss()
            }
        } finally {
            // A replaced message must not clear its successor when it finishes.
            if (currentSnackbarData === data) currentSnackbarData = null
        }
    }

    private data class Visuals(
        @get:DrawableRes
        override val message: Int,
        @get:DrawableRes
        override val actionLabel: Int?,
        override val withDismissAction: Boolean,
        override val duration: SnackbarDuration,
    ) : SnackbarVisuals

    private class SnackbarDataImpl(
        override val visuals: SnackbarVisuals,
        private val continuation: CancellableContinuation<SnackbarResult>,
    ) : SnackbarData {
        override fun performAction() {
            if (continuation.isActive) continuation.resume(SnackbarResult.ActionPerformed)
        }

        override fun dismiss() {
            if (continuation.isActive) continuation.resume(SnackbarResult.Dismissed)
        }
    }
}


@Stable
interface SnackbarVisuals {
    @get:StringRes
    val message: Int

    @get:StringRes
    val actionLabel: Int?
    val withDismissAction: Boolean
    val duration: SnackbarDuration
}

@Stable
interface SnackbarData {
    val visuals: SnackbarVisuals

    /** Function to be called when Snackbar action has been performed to notify the listeners. */
    fun performAction()

    /** Function to be called when Snackbar is dismissed either by timeout or by the user. */
    fun dismiss()
}