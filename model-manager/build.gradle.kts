// model-manager — model download, SHA-256 validation, local storage, hot-swap.
// Standalone module. No dependency on engine-core or engine-native.
// Depends on engine-api only for shared public DTOs such as ModelInfo.
// All model file paths are resolved exclusively through this module.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "io.r2h.engine.model"
    compileSdk = 36

    defaultConfig {
        minSdk = 28
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildFeatures {
        buildConfig = false
        aidl = false
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":engine-api"))

    // Context access for filesDir, DownloadManager, ContentResolver.
    implementation(libs.androidx.core.ktx)

    // StateFlow for download progress; IO dispatcher for validation and file ops.
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit4)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
}