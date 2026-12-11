package dev.nesyou.scopai.data.models.downloads

import me.tatarka.inject.annotations.Inject
import java.io.File
import java.io.IOException
import java.security.MessageDigest

@Inject
class ModelDownloadFiles(private val modelDownloadDirectory: File?) {
    fun destination(modelId: String, token: String): File {
        val root = modelDownloadDirectory ?: throw IOException("External files unavailable")
        require(token.matches(Regex("[a-zA-Z0-9-]+"))) { "Invalid download token" }
        val name = MessageDigest.getInstance("SHA-256").digest(modelId.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(root, "$name-$token.litertlm")
    }

    fun prepare() {
        val root = modelDownloadDirectory ?: throw IOException("External files unavailable")
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot create model directory")
    }

    /** Not backed up: distinguishes this installation's enqueue from restored request IDs. */
    fun claim(modelId: String, token: String) {
        File(destination(modelId, token).path + ".owner").writeText(token)
    }

    fun hasClaim(modelId: String, token: String): Boolean = try {
        File(destination(modelId, token).path + ".owner").readText() == token
    } catch (_: IOException) {
        false
    }

    fun completedDestination(modelId: String, token: String): File =
        destination(modelId, token).let {
            File(
                it.parentFile,
                it.nameWithoutExtension + ".ready.litertlm"
            )
        }

    fun isCompletedValid(modelId: String, token: String, total: Long?): Boolean =
        validFile(completedDestination(modelId, token), total)

    /** Rename on the same volume: no second multi-gigabyte copy or system-owned final path. */
    fun complete(modelId: String, token: String, total: Long?): File? {
        val completed = completedDestination(modelId, token)
        if (validFile(completed, total)) return completed
        val staging = destination(modelId, token)
        if (!validFile(staging, total)) return completed.takeIf { validFile(it, total) }
        if (!staging.renameTo(completed) && !validFile(completed, total)) throw IOException("Cannot finalize model")
        return completed
    }

    private fun validFile(file: File, total: Long?): Boolean = try {
        if (!file.isFile || !file.canRead() || file.length() <= 0 || (total != null && total > 0 && file.length() != total)) {
            false
        } else {
            val prefix = file.inputStream().use { stream ->
                val buffer = ByteArray(256)
                val count = stream.read(buffer)
                String(buffer, 0, count.coerceAtLeast(0), Charsets.UTF_8).trimStart().lowercase()
            }
            val errorPrefixes = listOf(
                "<html", "<!doctype html", "<?xml", "<error",
                "access denied", "unauthorized", "forbidden", "not found", "{\"error\""
            )
            errorPrefixes.none(prefix::startsWith)
        }
    } catch (_: IOException) {
        false
    }

    fun delete(modelId: String, token: String) {
        val file = destination(modelId, token)
        if (file.exists() && !file.delete()) throw IOException("Cannot remove partial model")
        val completed = completedDestination(modelId, token)
        if (completed.exists() && !completed.delete()) throw IOException("Cannot remove model")
        val marker = File(file.path + ".owner")
        if (marker.exists() && !marker.delete()) throw IOException("Cannot remove attempt ownership")
    }
}
