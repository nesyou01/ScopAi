package dev.nesyou.scopai.data.models.di

import android.content.Context
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.repository.DefaultModelRepository
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import kotlinx.serialization.json.Json
import me.tatarka.inject.annotations.Provides

interface DataModelsComponent {
    @Provides
    @Singleton
    fun provideModelRepository(
        context: Context,
        appDispatchers: AppDispatchers,
        json: Json,
    ): ModelRepository =
        DefaultModelRepository(
            AssetModelDataSource(
                context = context,
                appDispatchers = appDispatchers,
                json = json,
            ),
        )
}
