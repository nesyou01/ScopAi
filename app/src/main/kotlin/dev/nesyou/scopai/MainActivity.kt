package dev.nesyou.scopai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.nesyou.scopai.di.AndroidActivityUiComponent

class MainActivity : ComponentActivity() {
    lateinit var component: AndroidActivityUiComponent
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        component = AndroidActivityUiComponent.create(this)

        enableEdgeToEdge()

        setContent {
            component.content()
        }
    }
}
