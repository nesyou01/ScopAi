package dev.nesyou.scopai.data.inference

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel

internal class LiteRtEngineFactory(private val cacheDirectoryPath: String) : NativeEngineFactory {
    override fun create(inferenceModel: InferenceModel): NativeEngine {
        val engine = Engine(
            EngineConfig(
                modelPath = inferenceModel.modelPath,
                backend = when (inferenceModel.backend) {
                    InferenceBackend.CPU -> Backend.CPU()
                    InferenceBackend.GPU -> Backend.GPU()
                },
                cacheDir = cacheDirectoryPath,
            ),
        )
        return object : NativeEngine {
            override fun initialize() = engine.initialize()
            override fun createConversation(): NativeConversation = LiteRtConversation(
                engine.createConversation(ConversationConfig(automaticToolCalling = false)),
            )
            override fun close() = engine.close()
        }
    }
}
