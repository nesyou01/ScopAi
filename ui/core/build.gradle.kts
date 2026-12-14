plugins {
    id("com.nesyou.android.library")
    id("com.nesyou.compose")
}

android {
    namespace = "dev.nesyou.scopai.ui.core"
}

dependencies {
    api(projects.ui.resources)
    api(libs.kotlinx.datetime)

    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.runtime)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    api(libs.androidx.lifecycle.runtime.compose)
    api(libs.androidx.compose.ui.graphics)
    api(libs.circuit.foundation)
    api(libs.circuit.overlay)
    api(libs.circuitx.subcircuit)
}
