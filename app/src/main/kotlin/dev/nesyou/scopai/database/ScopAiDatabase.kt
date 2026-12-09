package dev.nesyou.scopai.database

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity

@Database(
    entities = [AiModelEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ScopAiDatabase : RoomDatabase() {
    abstract fun aiModelDao(): AiModelDao

    companion object {
        const val FILE_NAME = "scopai.db"
    }
}
