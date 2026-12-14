package dev.nesyou.scopai.data.chat.paging

import androidx.paging.Pager
import androidx.paging.PagingConfig
import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.domain.chat.model.Conversation
import me.tatarka.inject.annotations.Inject

@Inject
class ConversationsPager(
    private val chatDao: ChatDao,
) {
    operator fun invoke(
        pageSize: Int = 20,
        query: String = "",
        pinnedIds: List<String> = emptyList(),
    ): Pager<Int, Conversation> = Pager(
        config = PagingConfig(
            pageSize = pageSize,
            initialLoadSize = pageSize,
        ),
        pagingSourceFactory = { chatDao.conversationsPagingSource(query.trim(), pinnedIds) },
    )
}
