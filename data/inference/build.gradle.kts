plugins {
    id("com.nesyou.android.library")
}

android {
    namespace = "dev.nesyou.scopai.data.inference"
    buildFeatures { buildConfig = true }
    defaultConfig {
        buildConfigField("String", "LITERT_LM_VERSION", "\"${libs.versions.litertlm.get()}\"")
    }
}

dependencies {
    api(projects.domain)
    implementation(projects.data.core)
    implementation(libs.litertlm.android)
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.coroutines.test)
}
