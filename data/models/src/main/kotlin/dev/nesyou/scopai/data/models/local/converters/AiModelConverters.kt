package dev.nesyou.scopai.data.models.local.converters

import androidx.room.TypeConverter
import kotlinx.serialization.json.Json

class AiModelConverters {
    @TypeConverter
    fun encodeStrings(values: List<String>): String = Json.encodeToString(values)

    @TypeConverter
    fun decodeStrings(value: String): List<String> = Json.decodeFromString(value)
}
