plugins {
    id("com.nesyou.android.library")
    id("com.nesyou.compose")
}

android {
    namespace = "dev.nesyou.scopai.ui.main"
}

dependencies {
    api(projects.ui.conversation)
    api(projects.ui.core)
    api(projects.ui.navigation)
    implementation(projects.data.core)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.circuit.serialization)
    implementation(libs.circuitx.gestureNavigation)
}
