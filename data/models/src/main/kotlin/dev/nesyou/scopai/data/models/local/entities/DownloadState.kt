package dev.nesyou.scopai.data.models.local.entities

enum class DownloadState {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    DOWNLOADED,
    FAILED,
}
