package dev.nesyou.scopai.ui.main.di

import androidx.savedstate.serialization.SavedStateConfiguration
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.CircuitSaveable
import com.slack.circuit.runtime.ui.Ui
import com.slack.circuit.serialization.SerializableCircuitSaver
import com.slack.circuit.subcircuit.SubCircuit
import com.slack.circuit.subcircuit.SubPresenterFactory
import com.slack.circuit.subcircuit.SubUiFactory
import dev.nesyou.scopai.data.core.scopes.ActivityScope
import dev.nesyou.scopai.ui.conversation.di.UiConversationComponent
import dev.nesyou.scopai.ui.main.AppContent
import dev.nesyou.scopai.ui.main.Content
import dev.nesyou.scopai.ui.main.main.MainPresenterFactory
import dev.nesyou.scopai.ui.main.main.MainUiFactory
import dev.nesyou.scopai.ui.navigation.AppScreen
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import me.tatarka.inject.annotations.IntoSet
import me.tatarka.inject.annotations.Provides

interface UiMainComponent : UiConversationComponent {
    @Provides
    @IntoSet
    @ActivityScope
    fun provideMainPresenterFactory(factory: MainPresenterFactory): Presenter.Factory = factory

    @Provides
    @IntoSet
    @ActivityScope
    fun provideMainUiFactory(factory: MainUiFactory): Ui.Factory = factory

    @OptIn(ExperimentalSerializationApi::class)
    @Provides
    @ActivityScope
    fun provideCircuit(
        uiFactories: Set<Ui.Factory>,
        presenterFactories: Set<Presenter.Factory>,
    ): Circuit = Circuit.Builder()
        .addUiFactories(uiFactories)
        .addPresenterFactories(presenterFactories)
        .setCircuitSaver(
            SerializableCircuitSaver(
                SavedStateConfiguration {
                    serializersModule = SerializersModule {
                        polymorphic(CircuitSaveable::class) {
                            subclassesOfSealed(AppScreen.serializer())
                        }
                    }
                }
            )
        )
        .build()

    @Provides
    @ActivityScope
    fun provideSubCircuit(
        uiFactories: Set<SubUiFactory>,
        presenterFactories: Set<SubPresenterFactory>,
    ): SubCircuit = SubCircuit.builder()
        .addUiFactories(uiFactories)
        .addPresenterFactories(presenterFactories)
        .build()

    @Provides
    @ActivityScope
    fun provideAppContent(content: AppContent): Content = content
}
