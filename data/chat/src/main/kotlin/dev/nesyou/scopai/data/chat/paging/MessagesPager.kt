package dev.nesyou.scopai.data.chat.paging

import androidx.paging.Pager
import androidx.paging.PagingConfig
import dev.nesyou.scopai.data.chat.local.daos.ChatDao
import dev.nesyou.scopai.domain.chat.model.Message
import me.tatarka.inject.annotations.Inject

@Inject
class MessagesPager(
    private val chatDao: ChatDao,
) {
    operator fun invoke(
        conversationId: String,
        pageSize: Int = 20,
    ): Pager<Int, Message> = Pager(
        config = PagingConfig(
            pageSize = pageSize,
            initialLoadSize = pageSize,
        ),
        pagingSourceFactory = { chatDao.messagesPagingSource(conversationId) },
    )
}
