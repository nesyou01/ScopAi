package dev.nesyou.scopai.data.models.downloads

import java.io.File

/** Blocking platform boundary; the coordinator calls it on the IO dispatcher. */
interface DownloadManagerClient {
    fun enqueue(url: String, title: String, destination: File): Long
    fun query(): List<SystemDownload>
    fun remove(id: Long)
}
