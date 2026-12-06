package dev.nesyou.grainai.gradle.conventions

import com.android.build.api.dsl.ApplicationExtension
import dev.nesyou.grainai.gradle.utils.configureAndroid
import dev.nesyou.grainai.gradle.utils.libs
import dev.nesyou.grainai.gradle.utils.versionAsInt
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")

        configureAndroid()

        extensions.configure<ApplicationExtension> {
            defaultConfig {
                targetSdk = libs.versionAsInt("android-targetSdk")
            }
        }
    }
}
