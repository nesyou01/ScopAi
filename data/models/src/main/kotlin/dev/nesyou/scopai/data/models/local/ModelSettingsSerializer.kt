package dev.nesyou.scopai.data.models.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.okio.OkioSerializer
import dev.nesyou.scopai.data.models.local.models.ModelSettings
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import me.tatarka.inject.annotations.Inject
import okio.BufferedSink
import okio.BufferedSource

@Inject
class ModelSettingsSerializer(
    private val json: Json,
) : OkioSerializer<ModelSettings> {
    override val defaultValue = ModelSettings()

    override suspend fun readFrom(source: BufferedSource): ModelSettings = try {
        json.decodeFromString(source.readUtf8())
    } catch (exception: SerializationException) {
        throw CorruptionException("Could not read model settings", exception)
    }

    override suspend fun writeTo(t: ModelSettings, sink: BufferedSink) {
        sink.writeUtf8(json.encodeToString(t))
    }
}
