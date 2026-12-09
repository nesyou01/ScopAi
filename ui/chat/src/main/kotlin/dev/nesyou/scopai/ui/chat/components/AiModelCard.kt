package dev.nesyou.scopai.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.ui.chat.R
import java.text.NumberFormat
import dev.nesyou.scopai.ui.resources.R as SharedR

@Composable
internal fun ModelCard(
    model: AiModel,
    modifier: Modifier = Modifier,
) {
    var optionsExpanded by rememberSaveable(model.id) { mutableStateOf(false) }
    var showDetails by rememberSaveable(model.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val size = remember(context, model) {
        Formatter.formatShortFileSize(context, model.sizeBytes)
    }

    if (showDetails) {
        ModelDetailsDialog(model = model, onDismiss = { showDetails = false })
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                            text = model.publisher.take(1).uppercase(),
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
                        text = listOf(
                            model.publisher,
                            formatParameters(model.parameterCount),
                            model.variant
                        )
                            .joinToString(" · "),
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

            if (optionsExpanded) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    }
                }
            }

            Text(
                text = listOfNotNull(size, model.quantization).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(SharedR.string.model_available),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    disabledContentColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                ),
            ) {
                Text(
                    text = stringResource(SharedR.string.model_download),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun ModelOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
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
                    Formatter.formatShortFileSize(LocalContext.current, model.sizeBytes)
                )
                ModelDetail(
                    stringResource(SharedR.string.model_parameters),
                    formatParameters(model.parameterCount)
                )
                model.quantization?.let {
                    ModelDetail(
                        stringResource(SharedR.string.model_quantization),
                        it
                    )
                }
                model.contextLength?.let {
                    ModelDetail(
                        stringResource(SharedR.string.model_context),
                        NumberFormat.getIntegerInstance().format(it)
                    )
                }
                ModelDetail(stringResource(SharedR.string.model_license), model.license)
                if (model.capabilities.isNotEmpty()) {
                    ModelDetail(
                        stringResource(SharedR.string.model_capabilities),
                        model.capabilities.joinToString(", ")
                    )
                }
                if (model.supportedBackends.isNotEmpty()) {
                    ModelDetail(
                        stringResource(SharedR.string.model_backends),
                        model.supportedBackends.joinToString(", ")
                    )
                }
                model.minLiteRtLmVersion?.let {
                    ModelDetail(stringResource(SharedR.string.model_min_runtime), it)
                }
                if (model.requiresAuthentication) {
                    Text(stringResource(SharedR.string.model_auth_required))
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

private fun formatParameters(count: Long): String {
    val format = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
    return if (count >= 100_000_000L) {
        format.format(count / 1_000_000_000.0) + "B"
    } else {
        format.format(count / 1_000_000.0) + "M"
    }
}
