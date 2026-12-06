package dev.nesyou.scopai.di

import android.app.Activity
import dev.nesyou.scopai.data.core.scopes.ActivityScope
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

@ActivityScope
@Component
abstract class AndroidActivityUiComponent(
    @Component val applicationComponent: AndroidApplicationComponent,
    @get:Provides val activity: Activity,
) {
    companion object {
        fun create(activity: Activity): AndroidActivityUiComponent =
            AndroidActivityUiComponent.create(AndroidApplicationComponent.from(activity), activity)
    }
}
