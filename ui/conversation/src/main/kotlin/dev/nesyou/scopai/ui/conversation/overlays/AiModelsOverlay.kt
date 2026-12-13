package dev.nesyou.scopai.ui.conversation.overlays

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import com.slack.circuit.overlay.Overlay
import com.slack.circuit.overlay.OverlayNavigator
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.components.AiModelsBottomSheet

internal class AiModelsOverlay(
    private val models: State<ImmutableList<AiModel>?>,
    private val selectedModel: State<AiModel?>,
) : Overlay<AiModelsEvent> {
    @Composable
    override fun Content(navigator: OverlayNavigator<AiModelsEvent>) {
        AiModelsBottomSheet(
            models = models.value,
            selectedModelId = selectedModel.value?.id,
            onDismissRequest = { navigator.finish(AiModelsEvent.Dismiss) },
            onEvent = navigator::finish,
        )
    }
}
