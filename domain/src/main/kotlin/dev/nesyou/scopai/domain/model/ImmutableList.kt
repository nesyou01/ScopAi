package dev.nesyou.scopai.domain.model

class ImmutableList<out T>(private val content: List<T> = emptyList()) : AbstractList<T>() {
    constructor(vararg content: T) : this(content.toList())

    override val size: Int = content.size

    override fun get(index: Int): T = content[index]
}
