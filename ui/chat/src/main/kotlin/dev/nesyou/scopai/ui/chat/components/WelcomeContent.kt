package dev.nesyou.scopai.ui.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nesyou.scopai.ui.chat.R

//
// Created by Youness Lagmah on 12/7/26.
//

@Composable
internal fun WelcomeContent(
    modifier: Modifier = Modifier,
    onChangeDraft: (String) -> Unit
) {
    val planPrompt = stringResource(R.string.chat_plan_prompt)
    val writingPrompt = stringResource(R.string.chat_writing_prompt)
    val explorePrompt = stringResource(R.string.chat_explore_prompt)


    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        WelcmeChatModelActions(
            onChooseModel = {},
            onGetModels = {},
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 25.dp)
        )

        Text(
            text = stringResource(R.string.chat_eyebrow),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )

        Text(
            text = stringResource(R.string.chat_headline),
            style = MaterialTheme.typography.displayMedium,
        )

        Text(
            text = stringResource(R.string.chat_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )


        Column {
            SuggestionRow(
                title = stringResource(R.string.chat_plan_title),
                subtitle = stringResource(R.string.chat_plan_subtitle),
                icon = R.drawable.ic_sparkle,
                onClick = { onChangeDraft(planPrompt) },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()

            SuggestionRow(
                title = stringResource(R.string.chat_writing_title),
                subtitle = stringResource(R.string.chat_writing_subtitle),
                icon = R.drawable.ic_edit,
                onClick = { onChangeDraft(writingPrompt) },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()

            SuggestionRow(
                title = stringResource(R.string.chat_explore_title),
                subtitle = stringResource(R.string.chat_explore_subtitle),
                icon = R.drawable.ic_book,
                onClick = { onChangeDraft(explorePrompt) },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()
        }
    }
}
