package dev.nesyou.scopai.ui.main.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.ui.core.components.AppLogo
import dev.nesyou.scopai.ui.resources.R

@Composable
internal fun MainSidebar(
    isOpen: Boolean,
    downloadedCount: Int,
    settingsSelected: Boolean,
    onClose: () -> Unit,
    onNewChat: () -> Unit,
    onModels: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    conversations: @Composable () -> Unit,
) {
    val closeFocus = remember { FocusRequester() }

    SideEffect(isOpen) {
        if (isOpen) closeFocus.requestFocus()
    }

    Column(modifier = modifier.fillMaxHeight()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLogo()
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .focusProperties { canFocus = true }
                    .focusRequester(closeFocus)
            ) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.close_sidebar),
                )
            }
        }
        Button(
            onClick = onNewChat,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(20.dp))
                Text(
                    stringResource(R.string.new_conversation),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            conversations()
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.ai_models)) },
                selected = false,
                onClick = onModels,
                icon = { Icon(painterResource(R.drawable.ic_models), null) },
                badge = {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            stringResource(R.string.models_downloaded, downloadedCount),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.settings)) },
                selected = settingsSelected,
                onClick = onSettings,
                icon = { Icon(painterResource(R.drawable.ic_settings), null) },
            )
        }
    }
}
