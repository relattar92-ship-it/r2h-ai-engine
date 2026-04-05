// engine-api — the single module that all client apps import.
// Owns: AIDL interfaces, Parcelable data classes, EngineError codes.
// Must never depend on any other project module.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.parcelize)
}

// Published coordinates used by r2h-magician via composite build substitution.
group   = "io.r2h"
version = "0.1.0"

android {
    namespace  = "io.r2h.engine.api"
    compileSdk = 36

    defaultConfig {
        minSdk = 28
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildFeatures {
        // AIDL generation is required for IEngineService and IInferenceCallback.
        aidl      = true
        // No BuildConfig needed in a pure-contract module.
        buildConfig = false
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
    // No project dependencies. This module must remain standalone.
    // Android SDK provides Parcelable and IBinder — no additional imports needed.

    testImplementation(libs.junit4)
}
