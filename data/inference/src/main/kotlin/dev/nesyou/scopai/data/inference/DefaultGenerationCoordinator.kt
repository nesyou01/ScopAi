package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.GenerationStarted
import dev.nesyou.scopai.domain.inference.GenerationText
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.TextInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal class DefaultGenerationCoordinator(
    private val modelRepository: ModelRepository,
    private val textInference: TextInference,
    private val liteRtLmVersion: String,
) : GenerationCoordinator {
    private val mutex = Mutex()

    override fun generate(prompt: String, backend: InferenceBackend): Flow<GenerationEvent> = flow {
        require(prompt.isNotBlank()) { "A prompt must contain text" }
        check(mutex.tryLock()) { "Generation is already running" }
        try {
            val selected = checkNotNull(modelRepository.getSelectedModel().first()) { "Select a downloaded model" }
            check(selected.download.status == DownloadStatus.DOWNLOADED) { "Model is not downloaded" }
            require("text-generation" in selected.capabilities) { "Model does not support text generation" }
            val backendName = when (backend) {
                InferenceBackend.CPU -> "cpu"
                InferenceBackend.GPU -> "gpu"
            }
            require(backendName in selected.supportedBackends) { "Model does not support this backend" }
            selected.minLiteRtLmVersion?.let { minimumVersion ->
                require(versionAtLeast(liteRtLmVersion, minimumVersion)) { "Model requires a newer inference runtime" }
            }
            val path = checkNotNull(selected.download.localPath) { "Model file is unavailable" }
            val canonicalPath = withContext(Dispatchers.IO) {
                val file = File(path)
                require(file.isAbsolute && file.isFile && file.canRead() && file.length() > 0) {
                    "Model file must be an absolute, readable, nonempty file"
                }
                file.canonicalPath
            }
            val captured = InferenceModel(selected.id, canonicalPath, backend)
            emit(GenerationStarted(captured))
            textInference.generate(captured, prompt).collect { emit(GenerationText(it)) }
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun unload() {
        mutex.withLock { textInference.unload() }
    }

    private fun versionAtLeast(installedVersion: String, minimumVersion: String): Boolean {
        fun parse(versionString: String): List<Int> {
            require(versionString.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+"))) { "Invalid runtime version" }
            return versionString.split('.').map { it.toInt() }
        }
        val installed = parse(installedVersion)
        val required = parse(minimumVersion)
        for (index in installed.indices) {
            if (installed[index] != required[index]) return installed[index] > required[index]
        }
        return true
    }
}
