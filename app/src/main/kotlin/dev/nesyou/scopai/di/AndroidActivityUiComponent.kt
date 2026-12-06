package dev.nesyou.scopai.di

import android.app.Activity
import dev.nesyou.scopai.data.core.scopes.ActivityScope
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

    companion object {
        fun create(activity: Activity): AndroidActivityUiComponent =
            AndroidActivityUiComponent.create(AndroidApplicationComponent.from(activity), activity)
    }
}
