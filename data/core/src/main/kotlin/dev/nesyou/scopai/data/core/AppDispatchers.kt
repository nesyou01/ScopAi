package dev.nesyou.scopai.data.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainCoroutineDispatcher

class AppDispatchers(
    val main: CoroutineDispatcher = Dispatchers.Main,
    val io: CoroutineDispatcher = Dispatchers.IO,
    val default: CoroutineDispatcher = Dispatchers.Default,
) {
    val mainImmediate: CoroutineDispatcher
        get() = (main as? MainCoroutineDispatcher)?.immediate ?: main
}
