package dev.nesyou.scopai.ui.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.ui.chat.ChatEvent
import dev.nesyou.scopai.ui.core.formatting.rememberFormatShortFileSize
import dev.nesyou.scopai.ui.resources.R as SharedR

@Composable
internal fun ModelDownloadControls(
    model: AiModel,
    onEvent: (ChatEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val download = model.download
    val status = download.status
    val statusText = when (status) {
        DownloadStatus.NOT_DOWNLOADED -> stringResource(SharedR.string.model_available)
        DownloadStatus.QUEUED -> stringResource(SharedR.string.model_download_queued)
        DownloadStatus.DOWNLOADING -> stringResource(SharedR.string.model_download_running)
        DownloadStatus.PAUSED -> stringResource(SharedR.string.model_download_waiting)
        DownloadStatus.CANCELING -> stringResource(SharedR.string.model_download_canceling)
        DownloadStatus.DOWNLOADED -> stringResource(SharedR.string.model_downloaded)
        DownloadStatus.FAILED -> failureText(download.failure)
    }
    val buttonText = when (status) {
        DownloadStatus.NOT_DOWNLOADED -> stringResource(SharedR.string.model_download)
        DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED -> stringResource(SharedR.string.model_download_cancel)
        DownloadStatus.CANCELING -> stringResource(
            if (download.failure != null) SharedR.string.model_download_retry else SharedR.string.model_download_canceling,
        )
        DownloadStatus.DOWNLOADED -> stringResource(SharedR.string.model_downloaded)
        DownloadStatus.FAILED -> stringResource(SharedR.string.model_download_retry)
    }
    val buttonDescription = stringResource(SharedR.string.model_download_action_description, buttonText, model.name)
    val progressDescription = stringResource(SharedR.string.model_download_progress, model.name)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(statusText, style = MaterialTheme.typography.labelLarge,
            color = if (status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        if (status == DownloadStatus.CANCELING && download.failure != null) {
            Text(failureText(download.failure), style = MaterialTheme.typography.bodySmall)
        }
        if (status.isActive && status != DownloadStatus.CANCELING) {
            val progressModifier = Modifier.fillMaxWidth().semantics { contentDescription = progressDescription }
            val total = download.totalBytes?.takeIf { it > 0 }
            if (total != null) {
                val progress = (download.bytesDownloaded.toDouble() / total).coerceIn(0.0, 1.0).toFloat()
                LinearProgressIndicator(progress = { progress }, modifier = progressModifier)
                Text(stringResource(SharedR.string.model_download_bytes,
                    rememberFormatShortFileSize(download.bytesDownloaded),
                    rememberFormatShortFileSize(total)), style = MaterialTheme.typography.bodySmall)
            } else {
                LinearProgressIndicator(modifier = progressModifier)
                Text(rememberFormatShortFileSize(download.bytesDownloaded), style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedButton(
            onClick = {
                val event = when (status) {
                    DownloadStatus.NOT_DOWNLOADED -> ChatEvent.DownloadModel(model.id)
                    DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED -> ChatEvent.CancelDownload(model.id)
                    DownloadStatus.FAILED -> ChatEvent.RetryDownload(model.id)
                    DownloadStatus.CANCELING -> if (download.failure != null) ChatEvent.CancelDownload(model.id) else null
                    DownloadStatus.DOWNLOADED -> null
                }
                event?.let(onEvent)
            },
            enabled = status != DownloadStatus.DOWNLOADED && (status != DownloadStatus.CANCELING || download.failure != null),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = buttonDescription },
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(buttonText, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun failureText(failure: DownloadFailure?): String = stringResource(
    when (failure) {
        DownloadFailure.INSUFFICIENT_STORAGE -> SharedR.string.model_download_error_space
        DownloadFailure.STORAGE_UNAVAILABLE -> SharedR.string.model_download_error_storage
        DownloadFailure.INVALID_FILE -> SharedR.string.model_download_error_file
        DownloadFailure.HTTP -> SharedR.string.model_download_error_http
        DownloadFailure.CANNOT_START -> SharedR.string.model_download_error_start
        DownloadFailure.CLEANUP_FAILED -> SharedR.string.model_download_error_cleanup
        DownloadFailure.NETWORK, DownloadFailure.INTERRUPTED, null -> SharedR.string.model_download_error_network
    },
)
