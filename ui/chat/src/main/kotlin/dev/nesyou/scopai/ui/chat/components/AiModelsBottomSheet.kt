package dev.nesyou.scopai.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.ui.chat.R
import dev.nesyou.scopai.ui.core.components.AppBottomSheet
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import dev.nesyou.scopai.ui.core.theme.ScreenHorizontalPadding
import dev.nesyou.scopai.ui.resources.R as SharedR

// These are demo entries: download state never represents a file on disk.
private enum class DemoModel(
    @param:StringRes val title: Int,
    @param:StringRes val metadata: Int,
    val initial: String,
    val id: String,
) {
    Qwen(SharedR.string.qwen_name, SharedR.string.qwen_metadata, "Q", "qwen2.5-0.5b-instruct"),
    Llama(SharedR.string.llama_name, SharedR.string.llama_metadata, "L", "llama-3.2-1b-instruct"),
}

@Composable
internal fun AiModelsBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var downloadedNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var detailsName by rememberSaveable { mutableStateOf<String?>(null) }
    var useModelName by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedModelName by rememberSaveable { mutableStateOf<String?>(null) }
    val clipboard = LocalContext.current.getSystemService(ClipboardManager::class.java)

    AppBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        AiModelsContent(
            downloadedNames = downloadedNames,
            onDownload = { model ->
                if (model.name !in downloadedNames) {
                    downloadedNames = downloadedNames + model.name
                }
            },
            onUseModel = { useModelName = it.name },
            onDetails = { detailsName = it.name },
            onClose = onDismissRequest,
            expandedModelName = expandedModelName,
            onToggleOptions = { model ->
                expandedModelName = if (expandedModelName == model.name) null else model.name
            },
            onCopyId = { model ->
                clipboard.setPrimaryClip(ClipData.newPlainText("Model ID", model.id))
                expandedModelName = null
            },
            onRemove = { model ->
                downloadedNames = downloadedNames - model.name
                expandedModelName = null
            },
        )
    }
}

@Composable
private fun AiModelsContent(
    downloadedNames: List<String>,
    onDownload: (DemoModel) -> Unit,
    onUseModel: (DemoModel) -> Unit,
    onDetails: (DemoModel) -> Unit,
    onClose: () -> Unit,
    expandedModelName: String?,
    onToggleOptions: (DemoModel) -> Unit,
    onCopyId: (DemoModel) -> Unit,
    onRemove: (DemoModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ScreenHorizontalPadding,
                    end = ScreenHorizontalPadding,
                    bottom = 20.dp,
                ),
        ) {
            Text(
                text = stringResource(SharedR.string.models_title),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Normal),
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = stringResource(SharedR.string.models_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentPadding = PaddingValues(
                horizontal = ScreenHorizontalPadding,
                vertical = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(SharedR.string.models_section_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            SharedR.string.models_downloaded,
                            downloadedNames.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(DemoModel.entries, key = { it.name }) { model ->
                ModelCard(
                    model = model,
                    downloaded = model.name in downloadedNames,
                    onDownload = { onDownload(model) },
                    onUseModel = { onUseModel(model) },
                    onDetails = { onDetails(model) },
                    optionsExpanded = expandedModelName == model.name,
                    onToggleOptions = { onToggleOptions(model) },
                    onCopyId = { onCopyId(model) },
                    onRemove = { onRemove(model) },
                )
            }
            item { HorizontalDivider(Modifier.padding(top = 8.dp)) }
        }
    }
}

@Composable
private fun ModelCard(
    model: DemoModel,
    downloaded: Boolean,
    onDownload: () -> Unit,
    onUseModel: () -> Unit,
    onDetails: () -> Unit,
    optionsExpanded: Boolean,
    onToggleOptions: () -> Unit,
    onCopyId: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (downloaded) MaterialTheme.colorScheme.surfaceContainerLow
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (downloaded) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = model.initial,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(stringResource(model.title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(model.metadata),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleOptions) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert),
                        contentDescription = stringResource(
                            SharedR.string.model_more_options,
                            stringResource(model.title),
                        ),
                        tint = if (optionsExpanded) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            AnimatedVisibility(optionsExpanded) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(8.dp)) {
                        ModelOption(
                            text = stringResource(SharedR.string.model_view_details),
                            onClick = onDetails,
                        )

                        ModelOption(
                            text = stringResource(SharedR.string.model_copy_id),
                            onClick = onCopyId,
                        )

                        if (downloaded) {
                            ModelOption(
                                text = stringResource(SharedR.string.model_remove),
                                onClick = onRemove,
                                destructive = true,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (downloaded) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = stringResource(
                        if (downloaded) SharedR.string.model_downloaded
                        else SharedR.string.model_available,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(14.dp))

            val actionModifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
            if (downloaded) {
                Button(
                    onClick = onUseModel,
                    modifier = actionModifier,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        stringResource(SharedR.string.model_use),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onDownload,
                    modifier = actionModifier,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Text(
                        stringResource(SharedR.string.model_download),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (destructive) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = if (destructive) MaterialTheme.typography.labelLarge
            else MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun AiModelsPreview() {
    GrainAITheme(darkTheme = false) {
        AiModelsContent(
            downloadedNames = listOf(DemoModel.Qwen.name),
            onDownload = {},
            onUseModel = {},
            onDetails = {},
            onClose = {},
            expandedModelName = null,
            onToggleOptions = {},
            onCopyId = {},
            onRemove = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun ModelOptionsPreview() {
    GrainAITheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DemoModel.entries.forEach { model ->
                ModelCard(
                    model = model,
                    downloaded = model == DemoModel.Qwen,
                    onDownload = {},
                    onUseModel = {},
                    onDetails = {},
                    optionsExpanded = true,
                    onToggleOptions = {},
                    onCopyId = {},
                    onRemove = {},
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun AiModelsDarkPreview() {
    GrainAITheme(darkTheme = true) {
        AiModelsContent(
            downloadedNames = listOf(DemoModel.Qwen.name),
            onDownload = {},
            onUseModel = {},
            onDetails = {},
            onClose = {},
            expandedModelName = null,
            onToggleOptions = {},
            onCopyId = {},
            onRemove = {},
        )
    }
}
