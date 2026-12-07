package dev.nesyou.scopai.ui.chat.di

import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.ui.Ui
import dev.nesyou.scopai.data.core.scopes.ActivityScope
import dev.nesyou.scopai.ui.chat.ChatPresenterFactory
import dev.nesyou.scopai.ui.chat.ChatUiFactory
import me.tatarka.inject.annotations.IntoSet
import me.tatarka.inject.annotations.Provides

interface UiChatComponent {
    @Provides
    @IntoSet
    @ActivityScope
    fun provideChatPresenterFactory(factory: ChatPresenterFactory): Presenter.Factory = factory

    @Provides
    @IntoSet
    @ActivityScope
    fun provideChatUiFactory(factory: ChatUiFactory): Ui.Factory = factory
}
