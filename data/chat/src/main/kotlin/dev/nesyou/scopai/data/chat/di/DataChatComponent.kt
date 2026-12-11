package dev.nesyou.scopai.data.chat.di

import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.data.chat.repository.DefaultChatRepository
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import me.tatarka.inject.annotations.Provides

interface DataChatComponent {
    @Provides
    @Singleton
    fun provideChatRepository(chatDao: ChatDao): ChatRepository = DefaultChatRepository(chatDao)
}
