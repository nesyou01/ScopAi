package dev.nesyou.scopai.di

import android.content.Context
import androidx.room.Room
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import me.tatarka.inject.annotations.Provides

interface DatabaseComponent {
    @Provides
    @Singleton
    fun provideDatabase(context: Context, appDispatchers: AppDispatchers): ScopAiDatabase =
        createScopAiDatabase(
            Room.databaseBuilder(
                context.applicationContext,
                ScopAiDatabase::class.java,
                ScopAiDatabase.FILE_NAME,
            ),
            appDispatchers.io,
        )

    @Provides
    @Singleton
    fun provideAiModelDao(database: ScopAiDatabase): AiModelDao = database.aiModelDao()
}
