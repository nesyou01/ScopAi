plugins {
    id("com.nesyou.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.nesyou.scopai.ui.navigation"
}

dependencies {
    api(libs.circuit.runtime)
    api(libs.circuitx.subcircuit)
    api(libs.kotlinx.serialization)
}
