package dev.nesyou.scopai.data.inference.di

import android.content.Context
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.Singleton
import dev.nesyou.scopai.data.inference.BuildConfig
import dev.nesyou.scopai.data.inference.DefaultGenerationCoordinator
import dev.nesyou.scopai.data.inference.LiteRtEngineFactory
import dev.nesyou.scopai.data.inference.LiteRtTextInference
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.domain.inference.TextInference
import me.tatarka.inject.annotations.Provides

interface DataInferenceComponent {
    @Provides
    @Singleton
    fun provideTextInference(applicationContext: Context): TextInference =
        LiteRtTextInference(LiteRtEngineFactory(applicationContext.cacheDir.absolutePath))

    @Provides
    @Singleton
    fun provideGenerationCoordinator(
        modelRepository: ModelRepository,
        textInference: TextInference,
        appDispatchers: AppDispatchers,
    ): GenerationCoordinator =
        DefaultGenerationCoordinator(modelRepository, textInference, BuildConfig.LITERT_LM_VERSION, appDispatchers)
}
