package dev.nesyou.scopai.ui.conversation.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.nesyou.scopai.ui.resources.R as SharedR

@Composable
internal fun HistoryRenameDialog(
    draft: String,
    onDraftChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(SharedR.string.history_rename_title)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                label = { Text(stringResource(SharedR.string.history_conversation_title)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                enabled = draft.isNotBlank(),
                onClick = onConfirm,
            ) { Text(stringResource(SharedR.string.history_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(SharedR.string.history_cancel))
            }
        },
    )
}
