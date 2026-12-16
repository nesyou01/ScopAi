package dev.nesyou.scopai.data.inference

import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback

internal class LiteRtConversation(private val liteRtConversation: Conversation) :
    NativeConversation {
    override fun start(
        prompt: String,
        onTextDelta: (String) -> Unit,
        onGenerationComplete: (Throwable?) -> Unit
    ) {
        // Use callbacks to observe native completion even after the collector is cancelled.
        liteRtConversation.sendMessageAsync(
            prompt,
            object : MessageCallback {
                override fun onMessage(message: Message) {
                    onTextDelta(message.toString())
                }

                override fun onDone() {
                    onGenerationComplete(null)
                }

                override fun onError(throwable: Throwable) {
                    onGenerationComplete(throwable)
                }
            },
            maxOutputToken = InferenceContextBudget.MAX_OUTPUT_TOKENS,
        )
    }

    override fun cancel() = liteRtConversation.cancelProcess()
    override fun close() = liteRtConversation.close()
}
