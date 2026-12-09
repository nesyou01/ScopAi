package dev.nesyou.scopai.data.models.datasource

import android.content.Context
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.models.dto.AiModelDto
import dev.nesyou.scopai.data.models.dto.ModelCatalogDto
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

class AssetModelDataSource(
    private val context: Context,
    private val appDispatchers: AppDispatchers,
    private val json: Json,
) {
    suspend fun getModels(): List<AiModelDto> = withContext(appDispatchers.io) {
        readModels()
    }

    // For callers already running on a background thread, such as Room's onCreate.
    @OptIn(ExperimentalSerializationApi::class)
    fun readModels(): List<AiModelDto> {
        val catalog = context.assets.open(MODELS_ASSET_FILE_NAME).use {
            json.decodeFromStream<ModelCatalogDto>(it)
        }

        return catalog.models
    }

    private companion object {
        private const val MODELS_ASSET_FILE_NAME = "models.json"
    }
}
