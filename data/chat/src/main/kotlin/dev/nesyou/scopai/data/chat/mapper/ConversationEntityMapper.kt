package dev.nesyou.scopai.data.chat.mapper

import dev.nesyou.scopai.data.chat.local.entities.ConversationEntity
import dev.nesyou.scopai.domain.chat.model.Conversation

internal fun ConversationEntity.toDomain(): Conversation = Conversation(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
