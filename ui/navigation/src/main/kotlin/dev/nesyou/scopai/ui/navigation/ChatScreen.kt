package dev.nesyou.scopai.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class ChatScreen(val conversationId: String? = null) : AppScreen
