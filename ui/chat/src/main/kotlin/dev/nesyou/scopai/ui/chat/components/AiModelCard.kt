package dev.nesyou.scopai.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.model.DownloadStatus
import dev.nesyou.scopai.ui.chat.R
import dev.nesyou.scopai.ui.chat.overlays.AiModelsEvent
import dev.nesyou.scopai.ui.core.formatting.rememberFormatInteger
import dev.nesyou.scopai.ui.core.formatting.rememberFormatParameterCount
import dev.nesyou.scopai.ui.core.formatting.rememberFormatShortFileSize
import dev.nesyou.scopai.ui.resources.R as SharedR

@Composable
internal fun ModelCard(
    model: AiModel,
    modifier: Modifier = Modifier,
    onEvent: (AiModelsEvent) -> Unit = {},
    isSelected: Boolean = false,
) {
    var optionsExpanded by rememberSaveable(model.id) { mutableStateOf(false) }
    var showDetails by rememberSaveable(model.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val size = rememberFormatShortFileSize(model.sizeBytes)
    val parameters = rememberFormatParameterCount(model.parameterCount)
    val metadata = remember(model.publisher, parameters, model.variant) {
        "${model.publisher} · $parameters · ${model.variant}"
    }
    val fileMetadata = remember(size, model.quantization) {
        model.quantization?.let { "$size · $it" } ?: size
    }
    val downloaded = model.download.status == DownloadStatus.DOWNLOADED
    val initial = remember(model.publisher) { model.publisher.take(1).uppercase() }

    if (showDetails) {
        ModelDetailsDialog(
            model = model,
            onDismiss = { showDetails = false }
        )
    }

    Surface(
        modifier = modifier.semantics { selected = isSelected },
        shape = RoundedCornerShape(20.dp),
        color = if (downloaded) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
                .compositeOver(MaterialTheme.colorScheme.surface)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            when {
                isSelected -> MaterialTheme.colorScheme.primary
                downloaded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = metadata,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { optionsExpanded = !optionsExpanded }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert),
                        contentDescription = stringResource(
                            SharedR.string.model_more_options,
                            model.name
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            AnimatedVisibility(visible = optionsExpanded) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Column(Modifier.padding(8.dp)) {
                        ModelOption(
                            text = stringResource(SharedR.string.model_view_details),
                            onClick = {
                                optionsExpanded = false
                                showDetails = true
                            },
                        )
                        ModelOption(
                            text = stringResource(SharedR.string.model_copy_id),
                            onClick = {
                                context.getSystemService(ClipboardManager::class.java)
                                    .setPrimaryClip(ClipData.newPlainText(model.name, model.id))
                                optionsExpanded = false
                            },
                        )
                        if (downloaded) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            ModelOption(
                                text = stringResource(SharedR.string.model_remove),
                                contentColor = MaterialTheme.colorScheme.error,
                                onClick = {
                                    optionsExpanded = false
                                    onEvent(AiModelsEvent.Remove(model.id))
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = fileMetadata,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))

            ModelDownloadControls(model = model, onEvent = onEvent, isSelected = isSelected)
        }
    }
}

@Composable
private fun ModelOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun ModelDetailsDialog(model: AiModel, onDismiss: () -> Unit) {
    val size = rememberFormatShortFileSize(model.sizeBytes)
    val parameters = rememberFormatParameterCount(model.parameterCount)
    val contextLength = model.contextLength?.let { rememberFormatInteger(it) }
    val capabilities = remember(model.capabilities) { model.capabilities.joinToString(", ") }
    val backends = remember(model.supportedBackends) { model.supportedBackends.joinToString(", ") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(model.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(model.description)
                Text(model.id, style = MaterialTheme.typography.bodySmall)
                ModelDetail(
                    stringResource(SharedR.string.model_size),
                    size
                )
                ModelDetail(
                    stringResource(SharedR.string.model_parameters),
                    parameters
                )
                model.quantization?.let {
                    ModelDetail(
                        stringResource(SharedR.string.model_quantization),
                        it
                    )
                }
                contextLength?.let {
                    ModelDetail(
                        stringResource(SharedR.string.model_context),
                        it
                    )
                }
                ModelDetail(stringResource(SharedR.string.model_license), model.license)
                if (model.capabilities.isNotEmpty()) {
                    ModelDetail(
                        stringResource(SharedR.string.model_capabilities),
                        capabilities
                    )
                }
                if (model.supportedBackends.isNotEmpty()) {
                    ModelDetail(
                        stringResource(SharedR.string.model_backends),
                        backends
                    )
                }
                model.minLiteRtLmVersion?.let {
                    ModelDetail(stringResource(SharedR.string.model_min_runtime), it)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(SharedR.string.close)) }
        },
    )
}

@Composable
private fun ModelDetail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
