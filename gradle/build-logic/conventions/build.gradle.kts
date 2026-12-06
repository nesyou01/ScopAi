plugins {
    `kotlin-dsl`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.composeCompiler.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApp") {
            id = "com.nesyou.android.app"
            implementationClass = "dev.nesyou.grainai.gradle.conventions.AndroidApplicationConventionPlugin"
        }

        register("androidLibrary") {
            id = "com.nesyou.android.library"
            implementationClass = "dev.nesyou.grainai.gradle.conventions.AndroidLibraryConventionPlugin"
        }

        register("compose") {
            id = "com.nesyou.compose"
            implementationClass = "dev.nesyou.grainai.gradle.conventions.ComposeConventionPlugin"
        }
    }
}
