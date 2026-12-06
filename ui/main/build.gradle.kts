plugins {
    id("com.nesyou.android.library")
    id("com.nesyou.compose")
}

android {
    namespace = "dev.nesyou.scopai.ui.main"
}

dependencies {
    api(projects.ui.core)
    implementation(projects.data.core)
}
