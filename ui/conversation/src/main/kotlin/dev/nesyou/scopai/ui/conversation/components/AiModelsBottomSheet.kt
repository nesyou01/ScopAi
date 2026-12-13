package dev.nesyou.scopai.ui.conversation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.domain.aimodels.model.ModelDownload
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.conversation.overlays.AiModelsEvent
import dev.nesyou.scopai.ui.core.components.AppBottomSheet
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.core.theme.ScreenHorizontalPadding
import dev.nesyou.scopai.ui.resources.R as SharedR

@Composable
internal fun AiModelsBottomSheet(
    models: ImmutableList<AiModel>?,
    onDismissRequest: () -> Unit,
    onEvent: (AiModelsEvent) -> Unit,
    modifier: Modifier = Modifier,
    selectedModelId: String? = null,
) {
    AppBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier
    ) {
        AiModelsContent(models = models, onEvent = onEvent, selectedModelId = selectedModelId)
    }
}

@Composable
internal fun AiModelsContent(
    models: ImmutableList<AiModel>?,
    modifier: Modifier = Modifier,
    onEvent: (AiModelsEvent) -> Unit = {},
    selectedModelId: String? = null,
) {
    val sortedModels = remember(models) {
        models?.sortedByDescending { it.download.status == DownloadStatus.DOWNLOADED }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(
                start = ScreenHorizontalPadding,
                end = ScreenHorizontalPadding,
                bottom = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(SharedR.string.models_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(SharedR.string.models_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (models == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(ScreenHorizontalPadding, 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(SharedR.string.models_loading))
            }
        } else if (models.isEmpty()) {
            Text(
                text = stringResource(SharedR.string.models_empty),
                modifier = Modifier.padding(ScreenHorizontalPadding, 32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(
                    horizontal = ScreenHorizontalPadding,
                    vertical = 20.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "catalog-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pluralStringResource(SharedR.plurals.models_count, models.size, models.size),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            text = stringResource(
                                SharedR.string.models_downloaded,
                                models.count { it.download.status == DownloadStatus.DOWNLOADED },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(sortedModels.orEmpty(), key = { it.id }) { model ->
                    ModelCard(
                        model = model,
                        isSelected = model.id == selectedModelId,
                        onEvent = onEvent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 700)
@Composable
private fun AiModelsPreview() {
    GrainAITheme {
        AiModelsContent(models = previewCatalog)
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 700)
@Composable
private fun AiModelsDarkPreview() {
    GrainAITheme(darkTheme = true) {
        AiModelsContent(models = previewCatalog)
    }
}

private val previewCatalog = ImmutableList(
    AiModel(
        id = "qwen3-0.6b",
        name = "Qwen 3 0.6B",
        publisher = "Qwen",
        description = "A compact model for everyday conversations and reasoning.",
        parameterCount = 600_000_000,
        variant = "hybrid",
        quantization = "int4",
        sizeBytes = 586_000_000,
        contextLength = 4096,
        license = "Apache-2.0",
        capabilities = ImmutableList("text"),
        supportedBackends = ImmutableList("cpu", "gpu"),
        minLiteRtLmVersion = null,
        requiresAuthentication = false,
        downloadUrl = "",
        download = ModelDownload(status = DownloadStatus.DOWNLOADED, localPath = "/models/qwen"),
    ),
    AiModel(
        id = "llama-3.2-1b",
        name = "Llama 3.2",
        publisher = "Meta",
        description = "A lightweight instruction model.",
        parameterCount = 1_000_000_000,
        variant = "instruct",
        quantization = "int4",
        sizeBytes = 700_000_000,
        contextLength = 4096,
        license = "llama3.2",
        capabilities = ImmutableList("text"),
        supportedBackends = ImmutableList("cpu", "gpu"),
        minLiteRtLmVersion = null,
        requiresAuthentication = false,
        downloadUrl = "",
    ),
)
