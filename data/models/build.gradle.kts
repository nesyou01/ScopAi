plugins {
    id("com.nesyou.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.nesyou.scopai.data.models"

    sourceSets.getByName("test").resources.srcDir("src/main/assets")
}

dependencies {
    api(projects.domain)
    implementation(projects.data.core)
    implementation(libs.kotlinx.serialization)
    implementation(libs.room.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.coroutines.test)
}
