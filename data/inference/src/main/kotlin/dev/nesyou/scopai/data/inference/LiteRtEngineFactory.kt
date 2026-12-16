package dev.nesyou.scopai.data.inference

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import dev.nesyou.scopai.domain.inference.InferenceRole
import dev.nesyou.scopai.domain.inference.InferenceTurn

internal class LiteRtEngineFactory(private val cacheDirectoryPath: String) : NativeEngineFactory {
    override fun create(inferenceModel: InferenceModel): NativeEngine {
        val engine = Engine(
            EngineConfig(
                modelPath = inferenceModel.modelPath,
                backend = when (inferenceModel.backend) {
                    InferenceBackend.CPU -> Backend.CPU()
                    InferenceBackend.GPU -> Backend.GPU()
                },
                maxNumTokens = inferenceModel.contextLength ?: InferenceContextBudget.DEFAULT_CONTEXT_LENGTH,
                cacheDir = cacheDirectoryPath,
            ),
        )
        return object : NativeEngine {
            override fun initialize() = engine.initialize()
            override fun createConversation(history: List<InferenceTurn>): NativeConversation = LiteRtConversation(
                engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            "You are ScopAi, an on-device AI assistant. Answer identity questions directly.",
                        ),
                        initialMessages = history.map { turn ->
                            when (turn.role) {
                                InferenceRole.USER -> Message.user(turn.content)
                                InferenceRole.ASSISTANT -> Message.model(turn.content)
                            }
                        },
                        automaticToolCalling = false,
                        chatTemplate = if (inferenceModel.modelId == "qwen2.5-1.5b-instruct") {
                            qwen25ChatTemplate
                        } else {
                            null
                        },
                    ),
                ),
            )
            override fun close() = engine.close()
        }
    }
}
