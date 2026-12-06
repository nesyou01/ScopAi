package dev.nesyou.scopai.di

import android.app.Application
import android.content.Context
import dev.nesyou.scopai.ScopAiApplication
import dev.nesyou.scopai.data.core.scopes.Singleton
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

@Singleton
@Component
abstract class AndroidApplicationComponent(
    @get:Provides val application: Application,
) {
    abstract val context: Context

    @Provides
    @Singleton
    fun provideContext(application: Application): Context = application.applicationContext

    companion object {
        fun from(context: Context): AndroidApplicationComponent =
            (context.applicationContext as ScopAiApplication).component
    }
}
