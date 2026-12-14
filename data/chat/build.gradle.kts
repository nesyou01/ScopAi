plugins {
    id("com.nesyou.android.library")
}

android {
    namespace = "dev.nesyou.scopai.data.chat"
}

dependencies {
    api(projects.domain)
    api(libs.paging.common)
    implementation(projects.data.core)
    implementation(libs.room.runtime)
    implementation(libs.room.paging)
}
