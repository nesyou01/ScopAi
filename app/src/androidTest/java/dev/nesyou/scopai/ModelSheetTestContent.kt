package dev.nesyou.scopai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.ChatUi
import dev.nesyou.scopai.ui.conversation.chat.ChatPresenter
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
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
    val presenter = remember(repository, downloads) { ChatPresenter(repository, downloads) }
    ChatUi(presenter.present())
}
