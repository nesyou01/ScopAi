package dev.nesyou.scopai.domain.aimodels.model

data class ModelDownload(
    val status: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long? = null,
    val localPath: String? = null,
    val failure: DownloadFailure? = null,
)

enum class DownloadStatus {
    NOT_DOWNLOADED, QUEUED, DOWNLOADING, PAUSED, CANCELING, DOWNLOADED, FAILED;

    val isActive: Boolean
        get() = this == QUEUED || this == DOWNLOADING || this == PAUSED || this == CANCELING
}

enum class DownloadFailure {
    NETWORK, HTTP, INSUFFICIENT_STORAGE, STORAGE_UNAVAILABLE, INVALID_FILE,
    INTERRUPTED, CANNOT_START, CLEANUP_FAILED,
}
