package dev.nesyou.scopai.ui.conversation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import dev.nesyou.scopai.ui.core.formatting.rememberFormatShortFileSize
import dev.nesyou.scopai.ui.resources.R

@Composable
internal fun ModelDownloadControls(
    model: AiModel,
    onEvent: (AiModelsEvent) -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
) {
    val download = model.download
    val status = download.status
    val statusText = when (status) {
        DownloadStatus.NOT_DOWNLOADED -> stringResource(R.string.model_available)
        DownloadStatus.QUEUED -> stringResource(R.string.model_download_queued)
        DownloadStatus.DOWNLOADING -> stringResource(R.string.model_download_running)
        DownloadStatus.PAUSED -> stringResource(R.string.model_download_waiting)
        DownloadStatus.CANCELING -> stringResource(R.string.model_download_canceling)
        DownloadStatus.DOWNLOADED -> stringResource(R.string.model_downloaded)
        DownloadStatus.FAILED -> failureText(download.failure)
    }
    val buttonText = when (status) {
        DownloadStatus.NOT_DOWNLOADED -> stringResource(R.string.model_download)
        DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED -> stringResource(R.string.model_download_cancel)
        DownloadStatus.CANCELING -> stringResource(
            if (download.failure != null) R.string.model_download_retry else R.string.model_download_canceling,
        )
        DownloadStatus.DOWNLOADED -> stringResource(
            if (isSelected) R.string.model_selected else R.string.model_use,
        )
        DownloadStatus.FAILED -> stringResource(R.string.model_download_retry)
    }
    val buttonDescription = stringResource(R.string.model_download_action_description, buttonText, model.name)
    val progressDescription = stringResource(R.string.model_download_progress, model.name)
    val downloaded = status == DownloadStatus.DOWNLOADED
    Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (downloaded) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                statusText,
                style = MaterialTheme.typography.labelLarge,
                color = if (status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
        }
        if (status == DownloadStatus.CANCELING && download.failure != null) {
            Text(failureText(download.failure), style = MaterialTheme.typography.bodySmall)
        }
        if (status.isActive && status != DownloadStatus.CANCELING) {
            val progressModifier = Modifier.fillMaxWidth().semantics { contentDescription = progressDescription }
            val total = download.totalBytes?.takeIf { it > 0 }
            if (total != null) {
                val progress = (download.bytesDownloaded.toDouble() / total).coerceIn(0.0, 1.0).toFloat()
                LinearProgressIndicator(progress = { progress }, modifier = progressModifier)
                Text(stringResource(R.string.model_download_bytes,
                    rememberFormatShortFileSize(download.bytesDownloaded),
                    rememberFormatShortFileSize(total)), style = MaterialTheme.typography.bodySmall)
            } else {
                LinearProgressIndicator(modifier = progressModifier)
                Text(rememberFormatShortFileSize(download.bytesDownloaded), style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(
            onClick = {
                val event = when (status) {
                    DownloadStatus.NOT_DOWNLOADED -> AiModelsEvent.Download(model.id)
                    DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED -> AiModelsEvent.Cancel(model.id)
                    DownloadStatus.FAILED -> AiModelsEvent.Retry(model.id)
                    DownloadStatus.CANCELING -> if (download.failure != null) AiModelsEvent.Cancel(model.id) else null
                    DownloadStatus.DOWNLOADED -> AiModelsEvent.Use(model.id)
                }
                event?.let(onEvent)
            },
            enabled = !isSelected && (status != DownloadStatus.CANCELING || download.failure != null) &&
                (status != DownloadStatus.DOWNLOADED || !download.localPath.isNullOrBlank()),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { contentDescription = buttonDescription },
            shape = MaterialTheme.shapes.small,
            border = if (downloaded) null else BorderStroke(
                1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
            ),
            colors = if (downloaded) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(buttonText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun failureText(failure: DownloadFailure?): String =
    stringResource(modelDownloadFailureMessage(failure))

internal fun modelDownloadFailureMessage(failure: DownloadFailure?): Int =
    when (failure) {
        DownloadFailure.INSUFFICIENT_STORAGE -> R.string.model_download_error_space
        DownloadFailure.STORAGE_UNAVAILABLE -> R.string.model_download_error_storage
        DownloadFailure.INVALID_FILE -> R.string.model_download_error_file
        DownloadFailure.HTTP -> R.string.model_download_error_http
        DownloadFailure.CANNOT_START -> R.string.model_download_error_start
        DownloadFailure.CLEANUP_FAILED -> R.string.model_download_error_cleanup
        DownloadFailure.NETWORK, DownloadFailure.INTERRUPTED, null -> R.string.model_download_error_network
    }
