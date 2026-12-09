package dev.nesyou.scopai.data.models.local.daos

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.nesyou.scopai.data.models.local.entities.AiModelEntity

@Dao
interface AiModelDao {
    @Query("SELECT * FROM ai_models WHERE id = :id")
    suspend fun get(id: String): AiModelEntity?

    @Query("SELECT * FROM ai_models ORDER BY id")
    suspend fun getAll(): List<AiModelEntity>

    @Upsert
    suspend fun upsert(model: AiModelEntity)

    @Query("DELETE FROM ai_models WHERE id = :id")
    suspend fun delete(id: String)
}
