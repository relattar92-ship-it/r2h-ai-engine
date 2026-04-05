// app — foreground service host, engine status UI, model download UI, security management UI.
// This is the Android application module for the engine process.
// Must not contain inference logic, IPC implementation, or model storage logic.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace   = "io.r2h.engine"
    compileSdk  = 36

    defaultConfig {
        applicationId = "io.r2h.engine"
        minSdk        = 28
        targetSdk     = 35
        versionCode   = 1
        versionName   = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
        aidl        = false
        viewBinding = true
    }

    buildTypes {
        debug {
            isDebuggable   = true
            isMinifyEnabled = false
        }
        release {
            isDebuggable   = false
            isMinifyEnabled = false
            // Enable R8 before first production release and provide rules:
            // proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    // AIDL stubs and shared IPC data classes.
    implementation(project(":engine-api"))

    // Inference orchestration layer — the app starts/stops the service; core runs inside it.
    implementation(project(":engine-core"))

    // Model lifecycle management.
    implementation(project(":model-manager"))

    // Caller validation and allowlist management.
    implementation(project(":security"))

    // Local telemetry reads (stats screen).
    implementation(project(":telemetry"))

    // Android UI baseline.
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)

    // LifecycleService base class for EngineService.
    implementation(libs.lifecycle.service)
    implementation(libs.lifecycle.runtime.ktx)

    // Coroutines for non-blocking service operations.
    implementation(libs.kotlinx.coroutines.android)

    // Testing
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}
