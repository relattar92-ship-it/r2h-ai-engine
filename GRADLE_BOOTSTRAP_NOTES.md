# GRADLE_BOOTSTRAP_NOTES.md

---

## Project Structure Decision

The two projects are **separate Gradle builds connected via composite build**, not a single monorepo root.

| Project | Root | Gradle project name |
|---|---|---|
| `r2h-ai-engine` | `E:\Projects\r2h-ai-engine\` | `r2h-ai-engine` |
| `r2h-magician` | `E:\Projects\r2h-magician\` | `r2h-magician` |

`r2h-magician/settings.gradle.kts` uses `includeBuild("../r2h-ai-engine")` with a dependency substitution rule. This allows `engine-client` to reference `io.r2h:engine-api` as a Maven coordinate, and Gradle substitutes it with the `:engine-api` source module at build time. No AAR publishing step is required during development.

**Reason this was chosen over a shared root:** `E:\Projects\` contains many unrelated projects. Placing a `settings.gradle.kts` there would force all of them under one Gradle build, which is wrong. Each Android app is independently openable in Android Studio as its own project.

---

## Module Dependency Graph

```
r2h-ai-engine (standalone Gradle project)
│
├── :engine-api ──────────────────────────────── no project deps
│   group = "io.r2h", version = "0.1.0"
│   AIDL interfaces, Parcelable data classes, EngineError codes
│
├── :engine-native ────────────────────────────── no project deps
│   JNI bridge to llama.cpp (NDK 27.2.12479018)
│   CMake block commented out until CMakeLists.txt is created
│
├── :model-manager ────────────────────────────── no project deps
│   Model download, SHA-256 validation, manifest, hot-swap
│
├── :security ─────────────────────────────────── no project deps
│   Caller validation, allowlist, signature verification, rate limiting
│
├── :telemetry ────────────────────────────────── no project deps
│   Structured local event logging. Passive sink only.
│
├── :engine-core ──────────────────────────────── [:engine-api, :engine-native]
│   Inference orchestration, request queue, session manager
│   IEngineService.Stub implementation
│
└── :app ──────────────────────────────────────── [:engine-api, :engine-core,
    Foreground service host, status UI,                :model-manager, :security,
    model download UI, security management UI          :telemetry]


r2h-magician (composite build, includeBuild("../r2h-ai-engine"))
│
├── :ui ───────────────────────────────────────── no project deps
│   Shared design system: MessageBubble, InputBar, ErrorBanner, LoadingIndicator
│
├── :engine-client ────────────────────────────── ["io.r2h:engine-api"] → substituted with r2h-ai-engine/:engine-api
│   EngineClient: connect, disconnect, submit, cancelRequest, getStatus
│   ServiceConnection, DeathRecipient, exponential backoff reconnect
│
├── :feature-chat ─────────────────────────────── [:engine-client, :ui]
│   Chat screen, ChatViewModel, streaming token display
│
├── :feature-voice ────────────────────────────── [:engine-client, :ui]
│   SpeechRecognizer input, TextToSpeech output (on-device only)
│
└── :app ──────────────────────────────────────── [:engine-client, :feature-chat,
    Entry point, navigation, service connection init  :feature-voice, :ui]
```

### Cross-project dependency path

```
r2h-magician/:engine-client
    implementation("io.r2h:engine-api")
        ↓ substituted by includeBuild
    r2h-ai-engine/:engine-api
        ↓ sources at
    E:\Projects\r2h-ai-engine\engine-api\src\main\
```

---

## Module Boundary Rules (enforced by review; add Lint rule in E1-S2-T3)

| Module | May NOT import |
|---|---|
| `:engine-api` | Any other project module |
| `:engine-native` | `:app`, `:engine-api` |
| `:model-manager` | `:engine-core`, `:engine-native` |
| `:security` | `:engine-core`, `:engine-native`, `:model-manager` |
| `:telemetry` | Any other project module |
| `:engine-core` | `:app` |
| `:engine-client` | `:engine-core`, `:engine-native`, `:model-manager`, `:security`, `:telemetry` |
| `:feature-chat` | Engine-internal modules |
| `:feature-voice` | Engine-internal modules |
| `:ui` | Any project module |

---

## Namespace Map

| Module | Namespace | applicationId |
|---|---|---|
| `r2h-ai-engine:app` | `io.r2h.engine` | `io.r2h.engine` |
| `engine-api` | `io.r2h.engine.api` | — |
| `engine-core` | `io.r2h.engine.core` | — |
| `engine-native` | `io.r2h.engine.nativebridge` | — |
| `model-manager` | `io.r2h.engine.model` | — |
| `security` | `io.r2h.engine.security` | — |
| `telemetry` | `io.r2h.engine.telemetry` | — |
| `r2h-magician:app` | `io.r2h.magician` | `io.r2h.magician` |
| `engine-client` | `io.r2h.magician.client` | — |
| `feature-chat` | `io.r2h.magician.chat` | — |
| `feature-voice` | `io.r2h.magician.voice` | — |
| `ui` | `io.r2h.magician.ui` | — |

---

## Assumptions

1. **NDK version:** `27.2.12479018` (NDK r27c) is declared in `engine-native/build.gradle.kts`. The CMake block is commented out. This must be installed before uncommmenting: `sdkmanager "ndk;27.2.12479018"`. Verify the exact build number in your SDK Manager — it may differ slightly.

2. **`foregroundServiceType = "dataSync"`** is declared in `app/src/main/AndroidManifest.xml`. This is a placeholder. The correct service type depends on Play Store policy for AI engine apps. Review before submitting to Play Store. Alternatives: `specialUse` (requires justification), `dataSync` (most permissive for background data).

3. **`r2h-magician` existing source:** The existing `r2h-magician/app/src/main/` contains the legacy mystical app (Compose + Firebase + cloud AI). That code is incompatible with the new architecture. The `app/build.gradle.kts` has been replaced but the source directory has NOT been deleted. Migrate feature-by-feature.

4. **`r2h-magician/app/src/main/AndroidManifest.xml`** was NOT overwritten — the existing manifest references resources (`@string/app_name`, `@style/Theme.R2HMagician`) that must not be removed while legacy source exists. When migration begins, replace the manifest with the one documented in ARCHITECTURE_MAP.md.

5. **`compileSdk = 36`** targets Android 16. Verify this SDK is installed in the SDK Manager before opening the project.

6. **Gradle wrapper binaries** (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`) are NOT generated here — they are binary files. Run this once in each project root to install them:
   ```
   gradle wrapper --gradle-version 8.11.1
   ```
   Or use Android Studio's "Gradle sync" which will download the correct wrapper automatically if `gradle-wrapper.properties` is present.

7. **Version catalog synchronization:** `r2h-magician/gradle/libs.versions.toml` is a copy of `r2h-ai-engine/gradle/libs.versions.toml` (minus engine-only entries like `lifecycle-service`). They must be kept manually in sync. A future improvement is to share the catalog via a Gradle convention plugin or platform BOM.

8. **`minSdk = 28`** is set as specified. This is Android 9. `SharedMemory` (for large IPC payloads) is available from API 27. `EncryptedSharedPreferences` is available from API 23. No API-level issues anticipated at minSdk 28.

---

## First Module to Implement: `:engine-api`

`:engine-api` has no project dependencies and is the contract that every other module depends on. Nothing else can be implemented until the AIDL interface is defined. This is the correct first module.

### Next 3 files to create inside `engine-api`

**1. `src/main/aidl/io/r2h/engine/api/IInferenceCallback.aidl`**
```aidl
// Declared oneway so callbacks from the engine do not block the engine thread.
package io.r2h.engine.api;

oneway interface IInferenceCallback {
    void onToken(String requestId, String token);
    void onComplete(String requestId);
    void onError(String requestId, int errorCode, String message);
}
```

**2. `src/main/aidl/io/r2h/engine/api/IEngineService.aidl`**
```aidl
package io.r2h.engine.api;

import io.r2h.engine.api.IInferenceCallback;
import io.r2h.engine.api.InferenceRequest;
import io.r2h.engine.api.EngineStatus;

interface IEngineService {
    const int VERSION = 1;
    int getVersion();
    EngineStatus getStatus();
    String submitRequest(in InferenceRequest request, IInferenceCallback callback);
    void cancelRequest(String requestId);
    void registerClient(String clientId);
    void unregisterClient(String clientId);
}
```

**3. `src/main/java/io/r2h/engine/api/InferenceRequest.kt`**
```kotlin
package io.r2h.engine.api

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class InferenceRequest(
    val requestId: String,
    val clientId: String,
    val prompt: String,
    val maxTokens: Int,
    val temperature: Float,
) : Parcelable
```

After these 3 files exist, `EngineStatus`, `InferenceResult`, and `EngineError` follow in the same pattern. Once `engine-api` compiles, `engine-core` can begin implementing `IEngineService.Stub`.

---

## Gradle Risk and Version Alignment

| Risk | Detail | Action |
|---|---|---|
| **AGP 8.8.0 + Kotlin 2.1.0 compatibility** | AGP 8.8.0 supports Kotlin 2.x. Verify the exact AGP 8.8.0 release date and availability — it may be `8.7.x` as latest stable at time of reading. Check `https://developer.android.com/build/releases/gradle-plugin` | Update `agp` in version catalog to confirmed latest stable |
| **`compileSdk = 36`** | Android 16 SDK. May not be installed. | SDK Manager → Android 16 (API 36) → install |
| **Gradle 8.11.1 + configuration cache** | Configuration cache is enabled in `gradle.properties`. Some Android tasks are not yet compatible. If sync fails, set `org.gradle.configuration-cache=false` temporarily. | Re-enable after confirming all tasks are compatible |
| **Composite build + version catalog** | When `r2h-magician` uses `includeBuild`, Gradle resolves the included build's classpath first. If `r2h-ai-engine` fails to configure, `r2h-magician` fails entirely. Fix engine build errors before opening magician. | Always sync and build `r2h-ai-engine` first |
| **NDK 27.2.12479018 exact build number** | This may be `27.2.XXXXXXX` in your SDK install. The build number varies. | SDK Manager → NDK (Side by side) → confirm installed version number → update `ndkVersion` in `engine-native/build.gradle.kts` |
| **`mockk 1.13.13`** | MockK versions move quickly. Verify `1.13.13` exists on Maven Central before first sync. Update if not found. | Check `https://search.maven.org/artifact/io.mockk/mockk` |
| **`r2h-magician` legacy source incompatibility** | Existing `app/src/main/` uses Compose, Firebase, and cloud AI — all incompatible with the new build config. The build will fail for the existing source until it is migrated or deleted. | Create a new `app/src/main/java/io/r2h/magician/MainActivity.kt` and empty `Application` class as stubs; temporarily move legacy source to a separate branch |
| **`foregroundServiceType` Play Store policy** | Google may reject apps using `dataSync` for an AI inference service. Verify the exact policy before submitting. | Review Play Store policy on foreground service types for AI/ML workloads before first release submission |
