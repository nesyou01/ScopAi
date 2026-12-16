plugins {
    id("com.nesyou.android.app")
    id("com.nesyou.compose")

    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "dev.nesyou.scopai"

    defaultConfig {
        applicationId = "dev.nesyou.scopai"
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
}

dependencies {
    implementation(projects.ui.main)
    implementation(projects.ui.conversation)
    implementation(projects.data.core)
    implementation(projects.data.models)
    implementation(projects.data.chat)
    implementation(projects.data.inference)
    implementation(libs.kotlinx.serialization)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel)

    ksp(libs.kotlininject.compiler)


    implementation(libs.room.runtime)
    implementation(libs.room.paging)
    implementation(libs.sqlite.bundled)
    ksp(libs.room.compiler)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    androidTestImplementation(projects.ui.conversation)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.circuit.test)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.paging.testing)
}

room {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("me.tatarka.inject.generateCompanionExtensions", "true")
}
