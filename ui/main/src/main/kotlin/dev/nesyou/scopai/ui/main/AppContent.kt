package dev.nesyou.scopai.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.nesyou.scopai.ui.core.theme.GrainAITheme
import me.tatarka.inject.annotations.Inject

@Inject
class AppContent : Content {

    @Composable
    override operator fun invoke() {
        GrainAITheme {
            Surface(modifier = Modifier.fillMaxSize()) {
            }
        }
    }

}
