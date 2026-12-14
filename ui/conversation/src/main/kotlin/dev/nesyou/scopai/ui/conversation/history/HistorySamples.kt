package dev.nesyou.scopai.ui.conversation.history

import dev.nesyou.scopai.domain.chat.model.Conversation
import dev.nesyou.scopai.domain.model.ImmutableList

internal fun sampleHistoryConversations(): ImmutableList<Conversation> = ImmutableList(
    Conversation(
        id = "morning",
        title = "A calmer morning",
        createdAt = 0L,
        updatedAt = 0L,
    ),
    Conversation(
        id = "explain",
        title = "Explain something complex in a simple way.",
        createdAt = 0L,
        updatedAt = 0L,
    ),
)
