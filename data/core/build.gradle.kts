plugins {
    id("com.nesyou.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.nesyou.scopai.data.core"
}

dependencies {
    api(libs.kotlininject.runtime)
    api(libs.coroutines.core)
    api(libs.datastore)
    api(libs.datastoreOkio)
    api(libs.androidx.core.ktx)
}
