plugins {
    id("com.nesyou.android.library")
}

android {
    namespace = "dev.nesyou.scopai.data.chat"
}

dependencies {
    api(projects.domain)
    implementation(projects.data.core)
    implementation(libs.room.runtime)
}
