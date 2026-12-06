package dev.nesyou.grainai.gradle.utils

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure

internal fun Project.configureAndroid() {
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(17))
    }

    extensions.configure<CommonExtension> {
        compileSdk {
            version = release(libs.versionAsInt("android-compileSdk")) {
                minorApiLevel = libs.versionAsInt("android-compileSdkMinor")
            }
        }

        defaultConfig.minSdk = libs.versionAsInt("android-minSdk")

        compileOptions.apply {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }
}
