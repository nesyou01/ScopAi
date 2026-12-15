package dev.nesyou.scopai.ui.core.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.ui.resources.R

val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState> {
    error("SnackbarHostState must be provided")
}

@Composable
fun AppSnackbarProvider(
    hostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSnackbarHostState provides hostState,
    ) {
        Box(Modifier.fillMaxSize()) {
            content()

            AppSnackbarHost(hostState)
        }
    }
}

@Composable
fun AppSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        SnackbarHost(
            hostState = hostState,
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 75.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            AppSnackbar(data)
        }
    }
}

@Composable
internal fun AppSnackbar(data: SnackbarData) {
    Snackbar(
        action = data.visuals.actionLabel?.let { actionLabel ->
            { TextButton(onClick = data::performAction) { Text(stringResource(actionLabel.toInt())) } }
        },
        dismissAction = if (data.visuals.withDismissAction) {
            { TextButton(onClick = data::dismiss) { Text(stringResource(R.string.history_dismiss_error)) } }
        } else null,
        modifier = Modifier.widthIn(max = 360.dp),
        shape = MaterialTheme.shapes.extraSmall,
        containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Text(stringResource(data.visuals.message))
    }
}

/** Reports a new failure once; ordinary recomposition does not replay it. */
@Composable
fun ErrorSnackbarEffect(
    error: Any?,
    @StringRes message: Int,
    retry: (() -> Unit)? = null,
) {
    if (error == null) return
    val host = LocalSnackbarHostState.current
    val currentRetry = rememberUpdatedState(retry)
    val retryLabel = R.string.history_retry

    LaunchedEffect(error, host) {
        val result = host.showSnackbar(
            message = message,
            actionLabel = if (retry != null) retryLabel else null,
            withDismissAction = true,
        )
        if (result == SnackbarResult.ActionPerformed) currentRetry.value?.invoke()
    }
}
