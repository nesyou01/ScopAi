package dev.nesyou.scopai.data.inference

internal interface NativeConversation {
    /** Either throws before starting, or delivers exactly one terminal callback. */
    fun start(prompt: String, onTextDelta: (String) -> Unit, onGenerationComplete: (Throwable?) -> Unit)
    fun cancel()
    fun close()
}
