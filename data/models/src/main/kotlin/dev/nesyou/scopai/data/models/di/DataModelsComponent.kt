package dev.nesyou.scopai.data.models.di

import android.app.DownloadManager
import android.content.Context
import androidx.room.RoomDatabase
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.data.core.utils.DataStoreFactory
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.downloads.AndroidDownloadManagerClient
import dev.nesyou.scopai.data.models.downloads.DefaultDownloadProgressObserver
import dev.nesyou.scopai.data.models.downloads.DefaultModelDownloads
import dev.nesyou.scopai.data.models.downloads.DownloadManagerClient
import dev.nesyou.scopai.data.models.downloads.ModelDownloadFiles
import dev.nesyou.scopai.data.models.local.AiModelDatabaseCallback
import dev.nesyou.scopai.data.models.local.ModelSettingsDataSource
import dev.nesyou.scopai.data.models.local.ModelSettingsSerializer
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.repository.DefaultModelRepository
import dev.nesyou.scopai.domain.aimodels.repository.DownloadProgressObserver
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import kotlinx.serialization.json.Json
import me.tatarka.inject.annotations.IntoSet
import me.tatarka.inject.annotations.Provides
import java.io.File

interface DataModelsComponent {
    @Provides
    @Singleton
    fun provideModelSettingsDataSource(
        dataStoreFactory: DataStoreFactory,
        modelSettingsSerializer: ModelSettingsSerializer,
    ): ModelSettingsDataSource = dataStoreFactory.create(
        serializer = modelSettingsSerializer,
        fileName = "model-settings.json",
    )

    @Provides
    @Singleton
    fun provideModelDownloads(
        aiModelDao: AiModelDao,
        downloadManagerClient: DownloadManagerClient,
        modelDownloadFiles: ModelDownloadFiles,
        appDispatchers: AppDispatchers,
    ): ModelDownloads =
        DefaultModelDownloads(aiModelDao, downloadManagerClient, modelDownloadFiles, appDispatchers)

    @Provides
    @Singleton
    fun provideDownloadManagerClient(downloadManagerClient: AndroidDownloadManagerClient): DownloadManagerClient =
        downloadManagerClient

    @Provides
    @Singleton
    fun provideDownloadProgressObserver(downloadProgressObserver: DefaultDownloadProgressObserver): DownloadProgressObserver =
        downloadProgressObserver

    @Provides
    @Singleton
    fun provideDownloadManager(context: Context): DownloadManager =
        context.getSystemService(DownloadManager::class.java)

    @Provides
    fun provideModelDownloadDirectory(context: Context): File? =
        context.getExternalFilesDir(null)?.resolve("models")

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
    fun provideModelRepository(
        aiModelDao: AiModelDao,
        downloadProgressObserver: DownloadProgressObserver,
        appDispatchers: AppDispatchers,
        modelSettingsDataSource: ModelSettingsDataSource,
    ): ModelRepository =
        DefaultModelRepository(aiModelDao, downloadProgressObserver, appDispatchers, modelSettingsDataSource)
}
