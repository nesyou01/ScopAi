plugins {
    id("com.nesyou.android.library")
}

android {
    namespace = "dev.nesyou.scopai.domain"
}

dependencies {
    api(libs.coroutines.core)
}
