package dev.nesyou.scopai.data.inference

import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.GenerationEvent
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceTurn
import dev.nesyou.scopai.domain.inference.TextInference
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
    private val appDispatchers: AppDispatchers,
) : GenerationCoordinator {
    private val mutex = Mutex()

    override suspend fun prepareModel(backend: InferenceBackend): InferenceModel {
        val selectedModel = checkNotNull(modelRepository.getSelectedModel().first()) { "Select a downloaded model" }
        return validateModel(selectedModel, backend)
    }

    override fun generate(
        inferenceModel: InferenceModel,
        prompt: String,
        history: List<InferenceTurn>,
    ): Flow<GenerationEvent> {
        val capturedHistory = history.toList()
        return flow {
            require(prompt.isNotBlank()) { "A prompt must contain text" }
            check(mutex.tryLock()) { "Generation is already running" }
            try {
                val catalogModel = checkNotNull(
                    modelRepository.getModels().first().firstOrNull { it.id == inferenceModel.modelId },
                ) { "Captured model is unavailable" }
                val validatedModel = validateModel(catalogModel, inferenceModel.backend)
                check(validatedModel == inferenceModel) { "Captured model artifact has changed" }
                emit(GenerationEvent.Started(inferenceModel))
                textInference.generate(inferenceModel, prompt, capturedHistory).collect { emit(GenerationEvent.Text(it)) }
            } finally {
                mutex.unlock()
            }
        }
    }

    private suspend fun validateModel(aiModel: AiModel, backend: InferenceBackend): InferenceModel {
        check(aiModel.download.status == DownloadStatus.DOWNLOADED) { "Model is not downloaded" }
        require("text-generation" in aiModel.capabilities) { "Model does not support text generation" }
        val backendName = when (backend) {
            InferenceBackend.CPU -> "cpu"
            InferenceBackend.GPU -> "gpu"
        }
        require(backendName in aiModel.supportedBackends) { "Model does not support this backend" }
        val contextLength = aiModel.contextLength
        require(contextLength == null || contextLength > 0) { "Invalid model context capacity" }
        aiModel.minLiteRtLmVersion?.let { minimumVersion ->
            require(versionAtLeast(liteRtLmVersion, minimumVersion)) { "Model requires a newer inference runtime" }
        }
        val modelPath = checkNotNull(aiModel.download.localPath) { "Model file is unavailable" }
        val canonicalPath = withContext(appDispatchers.io) {
            val modelFile = File(modelPath)
            require(modelFile.isAbsolute && modelFile.isFile && modelFile.canRead() && modelFile.length() > 0) {
                "Model file must be an absolute, readable, nonempty file"
            }
            modelFile.canonicalPath
        }
        return InferenceModel(aiModel.id, canonicalPath, backend, aiModel.contextLength)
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
