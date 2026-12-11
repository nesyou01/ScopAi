package dev.nesyou.scopai.data.chat.mapper

import dev.nesyou.scopai.data.chat.dto.PendingReplyDto
import dev.nesyou.scopai.domain.chat.model.PendingReply

internal fun PendingReplyDto.toDomain(): PendingReply = PendingReply(
    conversationId = conversationId,
    messageId = messageId,
    attemptId = attemptId,
)

internal fun PendingReply.toDto(): PendingReplyDto = PendingReplyDto(
    conversationId = conversationId,
    messageId = messageId,
    attemptId = attemptId,
)
