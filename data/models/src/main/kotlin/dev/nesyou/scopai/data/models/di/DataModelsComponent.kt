package dev.nesyou.scopai.data.models.di

import android.content.Context
import androidx.room.RoomDatabase
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.local.AiModelDatabaseCallback
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.repository.DefaultModelRepository
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import kotlinx.serialization.json.Json
import me.tatarka.inject.annotations.IntoSet
import me.tatarka.inject.annotations.Provides

interface DataModelsComponent {
    @Provides
    @IntoSet
    @Singleton
    fun provideAiModelDatabaseCallback(callback: AiModelDatabaseCallback): RoomDatabase.Callback = callback

    @Provides
    @Singleton
    fun provideAssetModelDataSource(
        context: Context,
        appDispatchers: AppDispatchers,
        json: Json,
    ): AssetModelDataSource =
        AssetModelDataSource(
            context = context,
            appDispatchers = appDispatchers,
            json = json,
        )

    @Provides
    @Singleton
    fun provideModelRepository(aiModelDao: AiModelDao, appDispatchers: AppDispatchers): ModelRepository =
        DefaultModelRepository(aiModelDao, appDispatchers)
}
