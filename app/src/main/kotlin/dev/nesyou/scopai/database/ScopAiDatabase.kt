package dev.nesyou.scopai.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.data.chat.local.entities.ConversationEntity
import dev.nesyou.scopai.data.chat.local.entities.MessageEntity
import dev.nesyou.scopai.data.models.local.daos.AiModelDao
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity

@Database(
    entities = [AiModelEntity::class, ConversationEntity::class, MessageEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class ScopAiDatabase : RoomDatabase() {
    abstract fun aiModelDao(): AiModelDao
    abstract fun chatDao(): ChatDao

    companion object {
        const val FILE_NAME = "scopai.db"
    }
}
