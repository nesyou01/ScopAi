package dev.nesyou.scopai.ui.conversation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.ui.core.theme.ScreenHorizontalPadding
import dev.nesyou.scopai.ui.resources.R

//
// Created by Youness Lagmah on 12/7/26.
//

@Composable
internal fun WelcomeContent(
    modifier: Modifier = Modifier,
    onChangeDraft: (String) -> Unit,
    onChooseModel: () -> Unit,
    selectedModelName: String? = null,
) {
    val planPrompt = stringResource(R.string.plan_prompt)
    val writingPrompt = stringResource(R.string.writing_prompt)
    val explorePrompt = stringResource(R.string.explore_prompt)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = ScreenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChatModelActions(
                onChooseModel = onChooseModel,
                selectedModelName = selectedModelName,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 25.dp)
            )

            Text(
                text = stringResource(R.string.eyebrow),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            Text(
                text = stringResource(R.string.headline),
                style = MaterialTheme.typography.displayMedium,
            )

            Text(
                text = stringResource(R.string.description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }


        Column(
            modifier = Modifier.padding(vertical = 16.dp)
        ) {
            SuggestionRow(
                title = stringResource(R.string.plan_title),
                subtitle = stringResource(R.string.plan_subtitle),
                icon = R.drawable.ic_sparkle,
                onClick = { onChangeDraft(planPrompt) },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()

            SuggestionRow(
                title = stringResource(R.string.writing_title),
                subtitle = stringResource(R.string.writing_subtitle),
                icon = R.drawable.ic_edit,
                onClick = { onChangeDraft(writingPrompt) },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()

            SuggestionRow(
                title = stringResource(R.string.explore_title),
                subtitle = stringResource(R.string.explore_subtitle),
                icon = R.drawable.ic_book,
                onClick = { onChangeDraft(explorePrompt) },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()
        }
    }
}
