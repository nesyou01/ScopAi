package dev.nesyou.scopai.di

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import dev.nesyou.scopai.data.core.AppDispatchers
import dev.nesyou.scopai.data.core.scopes.ActivityScope
import dev.nesyou.scopai.domain.aimodels.repository.ModelDownloads
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.chat.repository.ChatRepository
import dev.nesyou.scopai.domain.inference.GenerationCoordinator
import dev.nesyou.scopai.ui.conversation.generation.ChatGenerationController
import dev.nesyou.scopai.ui.main.Content
import dev.nesyou.scopai.ui.main.di.UiMainComponent
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

@ActivityScope
@Component
abstract class AndroidActivityUiComponent(
    @Component val applicationComponent: AndroidApplicationComponent,
    @get:Provides val activity: Activity,
) : UiMainComponent {
    abstract val content: Content
    abstract val chatGenerationController: ChatGenerationController

    @Provides
    @ActivityScope
    fun provideChatGenerationController(
        activity: Activity,
        modelRepository: ModelRepository,
        modelDownloads: ModelDownloads,
        chatRepository: ChatRepository,
        generationCoordinator: GenerationCoordinator,
        appDispatchers: AppDispatchers,
    ): ChatGenerationController = ViewModelProvider(
        activity as ViewModelStoreOwner,
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass == ChatGenerationController::class.java)
                @Suppress("UNCHECKED_CAST")
                return ChatGenerationController(
                    modelRepository, modelDownloads, chatRepository, generationCoordinator, appDispatchers,
                ) as T
            }
        },
    )[ChatGenerationController::class.java]

    companion object {
        fun create(activity: Activity): AndroidActivityUiComponent =
            AndroidActivityUiComponent.create(AndroidApplicationComponent.from(activity), activity)
    }
}
