plugins {
    id("com.nesyou.android.library")
    id("com.nesyou.compose")
}

android {
    namespace = "dev.nesyou.scopai.ui.conversation"
}

dependencies {
    implementation(projects.ui.core)
    implementation(projects.ui.navigation)
    implementation(projects.data.core)
    implementation(projects.data.chat)
    implementation(libs.paging.compose)
    implementation(projects.domain)
    api(libs.androidx.lifecycle.viewmodel)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
