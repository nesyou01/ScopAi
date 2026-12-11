package dev.nesyou.scopai.data.models.downloads

import android.app.DownloadManager
import android.net.Uri
import androidx.core.net.toUri
import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure
import me.tatarka.inject.annotations.Inject
import java.io.File
import java.io.IOException

@Inject
class AndroidDownloadManagerClient(private val downloadManager: DownloadManager) : DownloadManagerClient {
    override fun enqueue(url: String, title: String, destination: File): Long {
        val uri = url.toUri()
        require((uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrEmpty())
        val request = DownloadManager.Request(uri)
            .setTitle(title)
            .setMimeType("application/octet-stream")
            .setDestinationUri(Uri.fromFile(destination))
            .setAllowedOverMetered(false)
            .setAllowedOverRoaming(false)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
        return downloadManager.enqueue(request)
    }

    override fun query(): List<SystemDownload> {
        val cursor = downloadManager.query(DownloadManager.Query())
            ?: throw IOException("Download service unavailable")
        return cursor.use {
            val id = it.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
            val url = it.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)
            val local = it.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)
            val status = it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            val bytes = it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val total = it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val reason = it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)
            buildList {
                while (it.moveToNext()) {
                    val state = when (it.getInt(status)) {
                        DownloadManager.STATUS_PENDING -> TransferStatus.PENDING
                        DownloadManager.STATUS_RUNNING -> TransferStatus.RUNNING
                        DownloadManager.STATUS_PAUSED -> TransferStatus.PAUSED
                        DownloadManager.STATUS_SUCCESSFUL -> TransferStatus.SUCCESSFUL
                        DownloadManager.STATUS_FAILED -> TransferStatus.FAILED
                        else -> throw IOException("Unknown download status")
                    }
                    val path = it.getString(local)?.let(Uri::parse)?.let { uri ->
                        if (uri.scheme == "file") uri.path else null
                    }
                    add(
                        SystemDownload(
                            id = it.getLong(id),
                            url = it.getString(url),
                            path = path,
                            status = state,
                            bytes = it.getLong(bytes).coerceAtLeast(0),
                            total = it.getLong(total).takeIf { size -> size > 0 },
                            failure = if (state == TransferStatus.FAILED) failure(it.getInt(reason)) else null,
                        )
                    )
                }
            }
        }
    }

    override fun remove(id: Long) {
        downloadManager.remove(id)
    }

    private fun failure(reason: Int): DownloadFailure = when (reason) {
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> DownloadFailure.INSUFFICIENT_STORAGE
        DownloadManager.ERROR_DEVICE_NOT_FOUND, DownloadManager.ERROR_FILE_ERROR -> DownloadFailure.STORAGE_UNAVAILABLE
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> DownloadFailure.INVALID_FILE
        in 400..599 -> DownloadFailure.HTTP
        else -> DownloadFailure.NETWORK
    }
}
