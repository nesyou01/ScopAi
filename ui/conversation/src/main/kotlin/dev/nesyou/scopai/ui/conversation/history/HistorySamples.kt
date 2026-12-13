package dev.nesyou.scopai.ui.conversation.history

import dev.nesyou.scopai.domain.model.ImmutableList

internal fun sampleHistoryConversations(): ImmutableList<HistoryConversation> = ImmutableList(
    HistoryConversation(
        id = "morning",
        title = "A calmer morning",
        preview = "Let’s keep it simple. Here’s a little room to breathe: 5 min · Ease into the day…",
        metadata = "2 messages · Sample chat · Open",
    ),
    HistoryConversation(
        id = "explain",
        title = "Explain something complex in a simple way.",
        preview = "Start with the part you’re curious about. I’d break it into three pieces: the core…",
        metadata = "2 messages",
    ),
)
