plugins {
    id("com.nesyou.android.library")
    id("com.nesyou.compose")
}

android {
    namespace = "dev.nesyou.scopai.ui.chat"
}

dependencies {
    implementation(projects.ui.core)
    implementation(projects.ui.navigation)
    implementation(projects.data.core)
    implementation(projects.domain)
}
