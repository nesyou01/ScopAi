package dev.nesyou.scopai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.room.Room
import dev.nesyou.scopai.data.chat.paging.MessagesPager
import dev.nesyou.scopai.database.ScopAiDatabase
import dev.nesyou.scopai.database.createScopAiDatabase
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.chat.ChatPresenter
import dev.nesyou.scopai.ui.conversation.chat.ChatUi
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
internal fun ModelSheetTestContent(
    models: ImmutableList<AiModel>,
    events: MutableList<AiModelsEvent>? = null,
) {
    val catalog = remember { MutableStateFlow(models) }
    SideEffect { catalog.value = models }
    val repository = remember(events) {
        object : FakeModelRepository(onSelect = { events?.add(AiModelsEvent.Use(it)) }) {
            override fun getModels() = catalog
        }
    }
    val downloads = remember(events) {
        object : ModelDownloads {
            override suspend fun download(modelId: String) { events?.add(AiModelsEvent.Download(modelId)) }
            override suspend fun cancel(modelId: String) { events?.add(AiModelsEvent.Cancel(modelId)) }
            override suspend fun retry(modelId: String) { events?.add(AiModelsEvent.Retry(modelId)) }
            override suspend fun delete(modelId: String) { events?.add(AiModelsEvent.Remove(modelId)) }
        }
    }
    val context = LocalContext.current
    val database = remember(context) {
        createScopAiDatabase(
            Room.inMemoryDatabaseBuilder(context, ScopAiDatabase::class.java),
            Dispatchers.IO,
        )
    }
    DisposableEffect(database) { onDispose { database.close() } }
    val presenter = remember(repository, downloads, database) {
        ChatPresenter(
            repository, downloads, MessagesPager(database.chatDao()),
            createTestChatGenerationController(repository, downloads,
                dev.nesyou.scopai.data.chat.repository.DefaultChatRepository(database.chatDao())),
            null, com.slack.circuit.runtime.Navigator.NoOp,
        )
    }
    ChatUi(presenter.present())
}
