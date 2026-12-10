package dev.nesyou.scopai.data.models.downloads

import dev.nesyou.scopai.domain.aimodels.model.DownloadFailure

data class SystemDownload(
    val id: Long,
    val url: String,
    val path: String?,
    val status: TransferStatus,
    val bytes: Long = 0,
    val total: Long? = null,
    val failure: DownloadFailure? = null,
)
