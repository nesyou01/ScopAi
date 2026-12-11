package dev.nesyou.scopai.di

import android.app.Application
import android.content.Context
import dev.nesyou.scopai.ScopAiApplication
import dev.nesyou.scopai.data.chat.di.DataChatComponent
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.data.models.di.DataModelsComponent
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import kotlinx.serialization.json.Json
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

@Singleton
@Component
abstract class AndroidApplicationComponent(
    @get:Provides val application: Application,
) : DataModelsComponent, DataChatComponent, DatabaseComponent {
    abstract val aiModelDao: AiModelDao

    @Provides
    @Singleton
    fun provideContext(application: Application): Context = application.applicationContext

    @Provides
    @Singleton
    fun provideAppDispatchers(): AppDispatchers = AppDispatchers()

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    companion object {
        fun from(context: Context): AndroidApplicationComponent =
            (context.applicationContext as ScopAiApplication).component
    }
}
