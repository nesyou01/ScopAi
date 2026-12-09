package dev.nesyou.scopai.database

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.coroutines.CoroutineContext

fun createScopAiDatabase(
    builder: RoomDatabase.Builder<ScopAiDatabase>,
    queryContext: CoroutineContext,
    callbacks: Set<RoomDatabase.Callback> = emptySet(),
): ScopAiDatabase =
    builder.apply {
        callbacks.forEach { addCallback(it) }
    }.setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(queryContext)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
