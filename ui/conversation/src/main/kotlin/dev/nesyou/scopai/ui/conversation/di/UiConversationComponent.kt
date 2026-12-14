package dev.nesyou.scopai.ui.conversation.di

import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.subcircuit.SubPresenterFactory
import com.slack.circuit.subcircuit.SubUiFactory
import dev.nesyou.scopai.data.core.scopes.ActivityScope
import dev.nesyou.scopai.ui.conversation.chat.ChatPresenterFactory
import dev.nesyou.scopai.ui.conversation.chat.ChatUiFactory
import dev.nesyou.scopai.ui.conversation.history.HistoryPresenterFactory
import dev.nesyou.scopai.ui.conversation.history.HistoryUiFactory
import me.tatarka.inject.annotations.IntoSet
import me.tatarka.inject.annotations.Provides

interface UiConversationComponent {
    @Provides
    @IntoSet
    @ActivityScope
    fun provideChatPresenterFactory(factory: ChatPresenterFactory): Presenter.Factory = factory

    @Provides
    @IntoSet
    @ActivityScope
    fun provideChatUiFactory(factory: ChatUiFactory): Ui.Factory = factory

    @Provides
    @IntoSet
    @ActivityScope
    fun provideHistoryPresenterFactory(factory: HistoryPresenterFactory): SubPresenterFactory = factory

    @Provides
    @IntoSet
    @ActivityScope
    fun provideHistoryUiFactory(factory: HistoryUiFactory): SubUiFactory = factory
}
