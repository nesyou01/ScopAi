package dev.nesyou.scopai.data.chat.mapper

import dev.nesyou.scopai.data.chat.local.entities.MessageEntity
import dev.nesyou.scopai.domain.chat.model.Message

internal fun MessageEntity.toDomain(): Message = Message(
    id = id,
    conversationId = conversationId,
    position = position,
    role = role,
    content = content,
    status = status,
    createdAt = createdAt,
)
