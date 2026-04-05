// engine-native — JNI bridge to the native inference runtime (llama.cpp).
// Owns: NativeInferenceEngine.kt, JNI C++ source, CMake configuration.
// No project dependencies. Only engine-core is permitted to call this module.
//
// NDK SETUP REQUIRED:
//   Install NDK via SDK Manager: "NDK (Side by side)" → version 27.2.12479018
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace  = "io.r2h.engine.nativebridge"
    compileSdk = 36

    // Pin NDK version for reproducible native builds.
    // Install via: sdkmanager "ndk;27.2.12479018"
    ndkVersion = "27.2.12479018"

    defaultConfig {
        minSdk = 28
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")

        // Production target: arm64-v8a (NEON available on all ARMv8 Android devices).
        // Add "x86_64" here if emulator support is needed during development.
        ndk {
            abiFilters += setOf("arm64-v8a")
        }

        // CMake arguments forwarded to llama.cpp's build system.
        // LLAMA_NATIVE=OFF is critical for cross-compilation: it prevents the
        // host-native SIMD detection from emitting instructions unsupported on ARM.
        externalNativeBuild {
            cmake {
                arguments(
                    "-DLLAMA_BUILD_TESTS=OFF",
                    "-DLLAMA_BUILD_EXAMPLES=OFF",
                    "-DLLAMA_BUILD_SERVER=OFF",
                    "-DLLAMA_NATIVE=OFF",
                    "-DBUILD_SHARED_LIBS=OFF",
                    "-DCMAKE_BUILD_TYPE=Release",
                )
            }
        }
    }

    externalNativeBuild {
        cmake {
            path    = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildFeatures {
        buildConfig = false
        aidl        = false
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
    // No project dependencies. This module is a pure JNI bridge.
    // Coroutines are used to wrap blocking JNI calls on Dispatchers.IO.
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit4)
}
