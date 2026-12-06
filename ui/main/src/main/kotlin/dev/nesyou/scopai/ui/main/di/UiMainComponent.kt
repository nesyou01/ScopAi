package dev.nesyou.scopai.ui.main.di

import dev.nesyou.scopai.data.core.scopes.ActivityScope
import dev.nesyou.scopai.ui.main.AppContent
import dev.nesyou.scopai.ui.main.Content
import me.tatarka.inject.annotations.Provides

interface UiMainComponent {
    @Provides
    @ActivityScope
    fun provideAppContent(content: AppContent): Content = content
}
