package dev.nesyou.scopai.data.inference

internal interface NativeEngine {
    fun initialize()
    fun createConversation(): NativeConversation
    fun close()
}
