package dev.nesyou.scopai.data.models.local

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import dev.nesyou.scopai.data.models.datasource.AssetModelDataSource
import dev.nesyou.scopai.data.models.local.converters.AiModelConverters
import me.tatarka.inject.annotations.Inject

@Inject
class AiModelDatabaseCallback(
    private val modelDataSource: AssetModelDataSource,
) : RoomDatabase.Callback() {
    override fun onCreate(connection: SQLiteConnection) {
        seedModels(connection)
    }

    private fun seedModels(connection: SQLiteConnection) {
        val models = modelDataSource.readModels()
        val converters = AiModelConverters()

        // Use the opening connection: DAO calls would re-enter database initialization.
        connection.prepare(
            """
            INSERT OR IGNORE INTO ai_models (
                id, name, publisher, description, parameter_count, variant,
                quantization, size_bytes, context_length, license, capabilities,
                supported_backends, min_litert_lm_version, requires_authentication, download_url
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { statement ->
            for (model in models) {
                statement.bindText(1, model.id)
                statement.bindText(2, model.name)
                statement.bindText(3, model.publisher)
                statement.bindText(4, model.description)
                statement.bindLong(5, model.parameterCount)
                statement.bindText(6, model.variant)
                val quantization = model.quantization
                if (quantization == null) statement.bindNull(7) else statement.bindText(7, quantization)
                statement.bindLong(8, model.sizeBytes)
                val contextLength = model.contextLength
                if (contextLength == null) statement.bindNull(9) else statement.bindLong(9, contextLength.toLong())
                statement.bindText(10, model.license)
                statement.bindText(11, converters.encodeStrings(model.capabilities))
                statement.bindText(12, converters.encodeStrings(model.supportedBackends))
                val minLiteRtLmVersion = model.minLiteRtLmVersion
                if (minLiteRtLmVersion == null) {
                    statement.bindNull(13)
                } else {
                    statement.bindText(13, minLiteRtLmVersion)
                }
                statement.bindLong(14, if (model.requiresAuthentication) 1L else 0L)
                statement.bindText(15, model.downloadUrl)
                statement.step()
                statement.reset()
            }
        }
    }
}
