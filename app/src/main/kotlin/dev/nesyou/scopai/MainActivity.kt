package dev.nesyou.scopai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import dev.nesyou.scopai.di.AndroidActivityUiComponent
import dev.nesyou.scopai.ui.core.theme.GrainAITheme

class MainActivity : ComponentActivity() {
    lateinit var component: AndroidActivityUiComponent
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        component = AndroidActivityUiComponent.create(this)
        enableEdgeToEdge()
        setContent {
            GrainAITheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->

                }
            }
        }
    }
}
