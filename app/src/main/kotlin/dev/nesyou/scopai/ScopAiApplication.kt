package dev.nesyou.scopai

import android.app.Application
import dev.nesyou.scopai.di.AndroidApplicationComponent
import dev.nesyou.scopai.di.create

class ScopAiApplication : Application() {
    val component: AndroidApplicationComponent by lazy {
        AndroidApplicationComponent.create(this)
    }
}
