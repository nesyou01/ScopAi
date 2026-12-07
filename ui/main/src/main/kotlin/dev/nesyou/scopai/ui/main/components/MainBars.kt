package dev.nesyou.scopai.ui.main.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slack.circuit.runtime.screen.Screen
import dev.nesyou.scopai.ui.core.components.AppLogo
import dev.nesyou.scopai.ui.main.R
import dev.nesyou.scopai.ui.navigation.ChatScreen
import dev.nesyou.scopai.ui.navigation.HistoryScreen
import dev.nesyou.scopai.ui.navigation.SettingsScreen
import kotlinx.collections.immutable.persistentListOf
import dev.nesyou.scopai.ui.resources.R as SharedR

@Composable
internal fun MainTopBar(onNewChat: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        TopAppBar(
            title = { AppLogo() },
            actions = {
                FilledIconButton(
                    onClick = onNewChat,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(45.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(SharedR.string.new_chat),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        HorizontalDivider()
    }
}

@Composable
internal fun MainBottomBar(
    selectedTabScreen: Screen,
    onTabClicked: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            mainBottomBarItems.forEach { item ->
                val selected = item.screen == selectedTabScreen
                NavigationBarItem(
                    selected = selected,
                    onClick = { onTabClicked(item.screen) },
                    icon = {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(item.label),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

@Immutable
private data class MainBottomBarItem(
    val screen: Screen,
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
)

private val mainBottomBarItems = persistentListOf(
    MainBottomBarItem(
        screen = ChatScreen,
        icon = R.drawable.ic_chat,
        label = SharedR.string.chat,
    ),
    MainBottomBarItem(
        screen = HistoryScreen,
        icon = R.drawable.ic_history,
        label = SharedR.string.history,
    ),
    MainBottomBarItem(
        screen = SettingsScreen,
        icon = R.drawable.ic_settings,
        label = SharedR.string.settings,
    ),
)
