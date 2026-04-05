# ENGINEERING_TASK_BREAKDOWN.md

---

## Planning Assumptions

- Tasks are written at a granularity where a single engineer can complete one task in 2–8 hours
- Tasks labeled `[BLOCKER]` must be completed before any downstream task in the same epic can begin
- Each task maps to one module; no task spans multiple modules (cross-module wiring is a separate task)
- Task IDs follow: `E<epic>-S<story>-T<task>` (Epic-Story-Task)
- "Acceptance" tasks verify MODULE_ACCEPTANCE_CRITERIA.md criteria for the relevant module
- No task is created for Phase 8 (voice) in this breakdown — Phase 8 begins after Phase 7 exit criteria are met, and is planned separately

---

## Epic List

| ID | Epic Name | Phase | Primary Module(s) |
|---|---|---|---|
| E1 | Repo and Build Foundation | 0 | All |
| E2 | Engine Service Lifecycle | 1 | app |
| E3 | IPC Contract Definition | 2 | engine-api |
| E4 | Client Binding and Security | 2 | security, engine-core, engine-client |
| E5 | Native Inference Runtime | 3 | engine-native |
| E6 | Basic Inference Path (End-to-End) | 3 | engine-core, model-manager, app |
| E7 | Streaming and Queue | 4 | engine-native, engine-core, engine-api |
| E8 | Session Control and Cancellation | 4 | engine-core |
| E9 | Model Management | 5 | model-manager, app |
| E10 | Security Hardening | 6 | security, app |
| E11 | Telemetry | 7 | telemetry, engine-core, app |
| E12 | Chat Feature (Magician) | 3–4 | feature-chat, engine-client, ui |
| E13 | Stability and Soak Testing | 7 | all |

---

## Story Map and Task Breakdown

---

### E1 — Repo and Build Foundation

**Story E1-S1: Initialize r2h-ai-engine project**

| Task ID | Task | Estimate |
|---|---|---|
| E1-S1-T1 | Create Android project with Kotlin DSL Gradle; set minSdk=29, targetSdk=latest [BLOCKER] | 2h |
| E1-S1-T2 | Create module directories: app, engine-api, engine-core, engine-native, model-manager, security, telemetry | 1h |
| E1-S1-T3 | Configure each module's `build.gradle.kts` with correct dependencies per boundary rules | 2h |
| E1-S1-T4 | Add pinned versions for: KotlinX Serialization, Coroutines, AndroidX Core, Lifecycle, JUnit5, MockK | 1h |
| E1-S1-T5 | Add CMake stub in `engine-native` (empty `CMakeLists.txt`, no native source) | 1h |
| E1-S1-T6 | Confirm `./gradlew assembleDebug` passes with zero errors and zero warnings | 1h |

**Story E1-S2: Code quality tooling**

| Task ID | Task | Estimate |
|---|---|---|
| E1-S2-T1 | Add `detekt` with strict ruleset; configure to fail build on violations | 1h |
| E1-S2-T2 | Add `.editorconfig` with indentation, line length, charset rules | 30m |
| E1-S2-T3 | Add module-guard Lint rule or equivalent plugin to enforce import boundaries | 3h |
| E1-S2-T4 | Confirm `./gradlew lint` and `./gradlew detekt` pass on empty project | 1h |

**Story E1-S3: Initialize r2h-magician project**

| Task ID | Task | Estimate |
|---|---|---|
| E1-S3-T1 | Create Android project with Kotlin DSL Gradle; set minSdk=29 [BLOCKER] | 2h |
| E1-S3-T2 | Create module directories: app, engine-client, feature-chat, feature-voice, ui | 1h |
| E1-S3-T3 | Configure module `build.gradle.kts` files; add placeholder dependency for `engine-api` | 1h |
| E1-S3-T4 | Confirm build passes; commit and tag `v0.0.1-scaffold` on both projects | 30m |

---

### E2 — Engine Service Lifecycle

**Story E2-S1: EngineService implementation**

| Task ID | Task | Estimate |
|---|---|---|
| E2-S1-T1 | Implement `EngineService` extending `Service`; return `START_STICKY` [BLOCKER] | 2h |
| E2-S1-T2 | Create notification channel in `Application.onCreate()`; use correct importance level | 1h |
| E2-S1-T3 | Implement `startForeground()` call within `onStartCommand()`; enforce 5-second window | 2h |
| E2-S1-T4 | Declare `EngineService` in `AndroidManifest.xml` with `android:process=":engine"` and `android:exported="true"` | 1h |
| E2-S1-T5 | Declare `FOREGROUND_SERVICE` and `POST_NOTIFICATIONS` permissions in manifest | 30m |
| E2-S1-T6 | Implement `EngineState` sealed class: `Idle`, `Loading`, `Ready`, `Error` | 1h |
| E2-S1-T7 | Expose `engineState: StateFlow<EngineState>` from `EngineService` | 1h |

**Story E2-S2: MainActivity**

| Task ID | Task | Estimate |
|---|---|---|
| E2-S2-T1 | Implement `MainActivity` that starts `EngineService` on `onCreate()` | 1h |
| E2-S2-T2 | Bind `MainActivity` to `EngineService` to observe `EngineState` | 2h |
| E2-S2-T3 | Display engine state text: "Starting", "Model loading", "Ready", "Error: <message>" | 2h |

**Story E2-S3: Acceptance verification**

| Task ID | Task | Estimate |
|---|---|---|
| E2-S3-T1 | Unit test: `EngineService.onStartCommand()` returns `START_STICKY` | 1h |
| E2-S3-T2 | Unit test: notification ID is non-zero; channel ID is defined | 1h |
| E2-S3-T3 | Instrumented test: service appears in `ActivityManager` 10 seconds after app close | 2h |
| E2-S3-T4 | Manual test: device idle 30 minutes; confirm service still running | 1h |

---

### E3 — IPC Contract Definition

**Story E3-S1: AIDL interface definition**

| Task ID | Task | Estimate |
|---|---|---|
| E3-S1-T1 | Create `IEngineService.aidl` with all methods and `VERSION = 1` constant [BLOCKER] | 3h |
| E3-S1-T2 | Create `IInferenceCallback.aidl` with `onToken`, `onComplete`, `onError` as `oneway` [BLOCKER] | 2h |
| E3-S1-T3 | Implement `InferenceRequest` as a `Parcelable` data class | 2h |
| E3-S1-T4 | Implement `InferenceResult` as a `Parcelable` data class | 1h |
| E3-S1-T5 | Implement `EngineStatus` as a `Parcelable` data class | 1h |
| E3-S1-T6 | Implement `EngineError` as a sealed class with: NONE, QUEUE_FULL, INFERENCE_TIMEOUT, ENGINE_UNAVAILABLE, UNAUTHORIZED, INTERNAL_ERROR, RATE_LIMITED | 1h |
| E3-S1-T7 | Create AIDL changelog document in `engine-api/docs/AIDL_CHANGELOG.md`; add Version 1 entry | 30m |

**Story E3-S2: engine-api AAR publishing**

| Task ID | Task | Estimate |
|---|---|---|
| E3-S2-T1 | Configure `engine-api` module to publish as Maven artifact to local repository | 2h |
| E3-S2-T2 | Write smoke test: create a throwaway Android project, import `engine-api` AAR, call one method | 2h |
| E3-S2-T3 | Unit tests: write/read round-trip for all Parcelable classes | 3h |

---

### E4 — Client Binding and Security

**Story E4-S1: Security module — first implementation**

| Task ID | Task | Estimate |
|---|---|---|
| E4-S1-T1 | Implement `CallerValidator` with `validate(callingUid: Int): ValidationResult` [BLOCKER] | 3h |
| E4-S1-T2 | Implement hardcoded dev allowlist in `CallerValidator` (document as temporary, add TODO with ticket reference) | 1h |
| E4-S1-T3 | Unit test: authorized UID returns `AUTHORIZED`; unauthorized UID returns `UNAUTHORIZED` | 1h |

**Story E4-S2: Engine-core — service binding**

| Task ID | Task | Estimate |
|---|---|---|
| E4-S2-T1 | Implement `EngineServiceImpl` as `IEngineService.Stub` [BLOCKER] | 2h |
| E4-S2-T2 | Implement `getVersion()` returning `IEngineService.VERSION` | 30m |
| E4-S2-T3 | Implement `getStatus()` returning static `EngineStatus{modelLoaded: false}` | 1h |
| E4-S2-T4 | Implement remaining methods returning `EngineError.ENGINE_UNAVAILABLE` (not stubs — explicit typed returns) | 1h |
| E4-S2-T5 | Wire `CallerValidator.validate()` as first call in every AIDL method | 2h |
| E4-S2-T6 | Wire `EngineServiceImpl` into `EngineService.onBind()` | 1h |
| E4-S2-T7 | `onBind()` returns `null` for unauthorized caller | 1h |
| E4-S2-T8 | Declare `r2h.permission.BIND_ENGINE` with `protectionLevel="signature"` in engine manifest | 1h |
| E4-S2-T9 | Register `IBinder.DeathRecipient` for each connected client in `onBind()` | 2h |

**Story E4-S3: EngineClient (r2h-magician)**

| Task ID | Task | Estimate |
|---|---|---|
| E4-S3-T1 | Implement `EngineClient` with `connect()`, `disconnect()`, `isConnected()` [BLOCKER] | 3h |
| E4-S3-T2 | Implement `ServiceConnection` with reconnection on `onServiceDisconnected()` | 2h |
| E4-S3-T3 | Implement exponential backoff reconnect: 1s, 2s, 4s, 8s, cap 30s | 2h |
| E4-S3-T4 | Wrap all `RemoteException` and `DeadObjectException` into typed `EngineError` | 2h |
| E4-S3-T5 | Implement `getStatus(): EngineStatus?` | 1h |
| E4-S3-T6 | Declare `r2h.permission.BIND_ENGINE` uses-permission in Magician manifest | 30m |
| E4-S3-T7 | Unit tests: connect, disconnect, error wrapping, reconnect backoff | 3h |
| E4-S3-T8 | Instrumented test: connect to live engine; force-stop engine; verify reconnect | 2h |

---

### E5 — Native Inference Runtime

**Story E5-S1: llama.cpp integration**

| Task ID | Task | Estimate |
|---|---|---|
| E5-S1-T1 | Add llama.cpp as git submodule in `engine-native/src/main/cpp/` [BLOCKER] | 1h |
| E5-S1-T2 | Write `CMakeLists.txt`: compile llama.cpp, target `arm64-v8a`, link `.so` | 4h |
| E5-S1-T3 | Confirm native `.so` builds with `./gradlew :engine-native:buildCMakeDebug` | 1h |

**Story E5-S2: JNI bridge — model load/unload**

| Task ID | Task | Estimate |
|---|---|---|
| E5-S2-T1 | Implement `engine_jni.cpp`: `loadModel(modelPath, contextSize)` → `jlong` (native context ptr) [BLOCKER] | 4h |
| E5-S2-T2 | Implement `engine_jni.cpp`: `unloadModel(ctx)` → free all native memory | 3h |
| E5-S2-T3 | Validate all input pointers in both functions; return error code (not crash) on invalid input | 2h |
| E5-S2-T4 | Implement `NativeInferenceEngine.kt`: `loadModel()` and `unloadModel()` calling JNI | 2h |

**Story E5-S3: JNI bridge — inference**

| Task ID | Task | Estimate |
|---|---|---|
| E5-S3-T1 | Implement `engine_jni.cpp`: `runInference(ctx, prompt, maxTokens)` → `jstring` (blocking, full response) [BLOCKER] | 6h |
| E5-S3-T2 | Implement `NativeInferenceEngine.kt`: `runInference()` on `Dispatchers.IO` | 2h |
| E5-S3-T3 | Instrumented test: load model, call `runInference("Hello")`, assert non-empty response | 2h |
| E5-S3-T4 | Benchmark test: measure model load time, tokens/sec; document with device spec | 2h |
| E5-S3-T5 | Memory leak test: load/unload cycle × 10; assert RSS delta < 10MB | 2h |

---

### E6 — Basic Inference Path (End-to-End)

**Story E6-S1: model-manager — basic model loading**

| Task ID | Task | Estimate |
|---|---|---|
| E6-S1-T1 | Implement `ModelMetadata` data class | 1h |
| E6-S1-T2 | Implement `ModelRepository.getActiveModel()` reading from hardcoded dev manifest | 2h |
| E6-S1-T3 | Implement `ModelRepository.getModelPath()` | 1h |
| E6-S1-T4 | Place development GGUF model in internal storage path for testing (script or manual step, documented) | 1h |

**Story E6-S2: engine-core — inference orchestration**

| Task ID | Task | Estimate |
|---|---|---|
| E6-S2-T1 | Implement `InferenceOrchestrator.execute(request: InferenceRequest): Result<InferenceResult>` [BLOCKER] | 4h |
| E6-S2-T2 | Implement prompt construction: system prompt + conversation turn + user prompt | 2h |
| E6-S2-T3 | Wire `InferenceOrchestrator` into `EngineServiceImpl.submitRequest()` | 2h |
| E6-S2-T4 | Wire model load into `EngineService.onCreate()` using `ModelRepository` | 2h |
| E6-S2-T5 | Update `getStatus()` to return real `modelLoaded`, `modelName`, `memoryUsageMb` | 2h |

**Story E6-S3: End-to-end acceptance**

| Task ID | Task | Estimate |
|---|---|---|
| E6-S3-T1 | Instrumented test: client submits prompt; asserts response received (CROSS-02) | 3h |
| E6-S3-T2 | Manual test on target device: measure end-to-end latency for a 50-token response | 1h |
| E6-S3-T3 | Verify memory usage via Android Studio Profiler during active inference | 2h |

---

### E7 — Streaming and Queue

**Story E7-S1: Streaming JNI**

| Task ID | Task | Estimate |
|---|---|---|
| E7-S1-T1 | Implement `engine_jni.cpp`: `runInferenceStream(ctx, prompt, maxTokens, tokenCallback)` [BLOCKER] | 5h |
| E7-S1-T2 | Implement token callback interface in JNI: Java object with `onToken(String): Boolean` | 3h |
| E7-S1-T3 | Update `NativeInferenceEngine.kt`: `runInferenceStream(onToken: (String) -> Boolean)` | 2h |
| E7-S1-T4 | Instrumented test: assert `onToken` called once per token; assert callback count matches response length | 2h |

**Story E7-S2: Cancellation**

| Task ID | Task | Estimate |
|---|---|---|
| E7-S2-T1 | Implement `cancelInference(ctx)` in JNI: set native cancellation flag | 2h |
| E7-S2-T2 | Implement `NativeInferenceEngine.cancelInference()` | 1h |
| E7-S2-T3 | Wire `cancelRequest(requestId)` in `EngineServiceImpl` → `NativeInferenceEngine.cancelInference()` | 2h |
| E7-S2-T4 | Instrumented test: start inference; cancel after first token; assert < 5 total tokens delivered | 2h |

**Story E7-S3: Request queue**

| Task ID | Task | Estimate |
|---|---|---|
| E7-S3-T1 | Implement `RequestQueue` with bounded capacity 10 [BLOCKER] | 3h |
| E7-S3-T2 | Implement `InferenceJob` data class | 1h |
| E7-S3-T3 | Implement queue drain coroutine: sequential processing on `Dispatchers.IO` | 3h |
| E7-S3-T4 | Wire `RequestQueue` into `EngineServiceImpl.submitRequest()` | 2h |
| E7-S3-T5 | Implement 60-second timeout: cancel inference if not complete; return `INFERENCE_TIMEOUT` | 3h |
| E7-S3-T6 | Unit test: queue at capacity; 11th enqueue returns `QUEUE_FULL` | 1h |
| E7-S3-T7 | Unit test: 60-second timeout triggers cancellation and `INFERENCE_TIMEOUT` error | 2h |

---

### E8 — Session Control

**Story E8-S1: SessionManager**

| Task ID | Task | Estimate |
|---|---|---|
| E8-S1-T1 | Implement `Session` data class: clientUid, conversationHistory, systemPrompt | 1h |
| E8-S1-T2 | Implement `SessionManager`: `getSession()`, `appendTurn()`, `clearSession()` | 3h |
| E8-S1-T3 | Wire `SessionManager` into `InferenceOrchestrator`: include history in prompt construction | 2h |
| E8-S1-T4 | Wire `SessionManager.clearSession()` into `DeathRecipient.binderDied()` | 1h |
| E8-S1-T5 | Unit test: second request includes first turn in constructed prompt | 2h |
| E8-S1-T6 | Unit test: session cleared after `unregisterClient()` | 1h |

---

### E9 — Model Management

**Story E9-S1: ModelDownloader**

| Task ID | Task | Estimate |
|---|---|---|
| E9-S1-T1 | Implement `ModelDownloader` using Android `DownloadManager` [BLOCKER] | 4h |
| E9-S1-T2 | Expose `downloadProgress: StateFlow<DownloadProgress>` | 2h |
| E9-S1-T3 | Implement download cancellation | 1h |
| E9-S1-T4 | Unit test: progress reported; download completes to correct internal path | 2h |

**Story E9-S2: ModelValidator**

| Task ID | Task | Estimate |
|---|---|---|
| E9-S2-T1 | Implement `ModelValidator.validate(path, expectedSha256): ValidationResult` | 3h |
| E9-S2-T2 | Implement streaming SHA-256 computation (chunked reads, no full file in memory) | 2h |
| E9-S2-T3 | Auto-delete corrupted file on `CORRUPTED` result | 1h |
| E9-S2-T4 | Unit tests: VALID, CORRUPTED, FILE_NOT_FOUND cases | 2h |

**Story E9-S3: ModelManifest and ModelSwitcher**

| Task ID | Task | Estimate |
|---|---|---|
| E9-S3-T1 | Implement `ModelManifest` as a JSON file in internal storage | 2h |
| E9-S3-T2 | Implement atomic manifest updates (write to temp, rename) | 1h |
| E9-S3-T3 | Implement `ModelSwitcher.switchModel()`: unload → validate → load | 3h |
| E9-S3-T4 | Unit tests: manifest persists; installed models list correct after add/delete | 2h |
| E9-S3-T5 | Instrumented test: model hot-swap completes; no inference gap > 15 seconds | 3h |

**Story E9-S4: Model management UI in engine app**

| Task ID | Task | Estimate |
|---|---|---|
| E9-S4-T1 | Add model list screen to `MainActivity` | 3h |
| E9-S4-T2 | Add download button with URL input and progress bar | 3h |
| E9-S4-T3 | Add activate and delete controls per model | 2h |

---

### E10 — Security Hardening

**Story E10-S1: Persistent allowlist**

| Task ID | Task | Estimate |
|---|---|---|
| E10-S1-T1 | Replace hardcoded dev allowlist with `EncryptedSharedPreferences` storage [BLOCKER] | 3h |
| E10-S1-T2 | Implement `addTrustedClient(uid, packageName, certHash)` | 2h |
| E10-S1-T3 | Implement `revokeTrustedClient(uid)` | 1h |
| E10-S1-T4 | Unit test: add, persist, reload, revoke — assert state correct at each step | 2h |

**Story E10-S2: Signature verification**

| Task ID | Task | Estimate |
|---|---|---|
| E10-S2-T1 | Implement `SignatureVerifier.verify(callingUid): Boolean` using `PackageManager` | 3h |
| E10-S2-T2 | Wire `SignatureVerifier` into `CallerValidator` | 1h |
| E10-S2-T3 | Instrumented test: two APKs with different signing certs; wrong cert rejected | 3h |

**Story E10-S3: Rate limiting**

| Task ID | Task | Estimate |
|---|---|---|
| E10-S3-T1 | Implement per-UID rate limiter: 20 requests per 60-second sliding window | 3h |
| E10-S3-T2 | Wire rate limiter into `CallerValidator.validate()` | 1h |
| E10-S3-T3 | Unit test: 21st request within window returns `RATE_LIMITED` | 1h |

**Story E10-S4: Security management UI**

| Task ID | Task | Estimate |
|---|---|---|
| E10-S4-T1 | Add trusted client list screen in engine app | 3h |
| E10-S4-T2 | Add add/revoke UI controls | 2h |

**Story E10-S5: CI security gate**

| Task ID | Task | Estimate |
|---|---|---|
| E10-S5-T1 | Add OWASP dependency-check to CI pipeline | 2h |
| E10-S5-T2 | Add Lint rule: no `android:exported="true"` component without explicit permission | 2h |
| E10-S5-T3 | Produce security sign-off document (A5 agent role) | 2h |

---

### E11 — Telemetry

**Story E11-S1: TelemetryWriter**

| Task ID | Task | Estimate |
|---|---|---|
| E11-S1-T1 | Define all `TelemetryEvent` subclasses [BLOCKER] | 2h |
| E11-S1-T2 | Implement `TelemetryWriter`: write newline-delimited JSON on `Dispatchers.IO` | 3h |
| E11-S1-T3 | Implement daily file rotation; retain max 10 files; delete oldest on overflow | 3h |
| E11-S1-T4 | Implement silent failure: `write()` never throws | 1h |
| E11-S1-T5 | Unit tests: 100 events written; file rotation triggers; silent failure on IOException | 3h |

**Story E11-S2: TelemetryReader and wiring**

| Task ID | Task | Estimate |
|---|---|---|
| E11-S2-T1 | Implement `TelemetryReader.getStats(): TelemetryStats` | 2h |
| E11-S2-T2 | Wire `TelemetryWriter` into `engine-core` at inference complete/error events | 2h |
| E11-S2-T3 | Wire `TelemetryWriter` into `security` for caller rejection events | 1h |
| E11-S2-T4 | Wire `TelemetryWriter` into `EngineService` for start/stop events | 1h |
| E11-S2-T5 | Add stats display screen in engine app | 2h |
| E11-S2-T6 | Unit test: `getStats()` returns correct counts after known event sequence | 1h |

---

### E12 — Chat Feature (Magician)

**Story E12-S1: UI shared components**

| Task ID | Task | Estimate |
|---|---|---|
| E12-S1-T1 | Implement `MessageBubble` Composable (user and assistant variants) | 2h |
| E12-S1-T2 | Implement `InputBar` Composable with send button | 2h |
| E12-S1-T3 | Implement `ErrorBanner` Composable | 1h |
| E12-S1-T4 | Implement `LoadingIndicator` Composable | 1h |
| E12-S1-T5 | Screenshot tests for all components (light + dark) | 2h |
| E12-S1-T6 | Accessibility check: all interactive elements ≥ 48dp touch target | 1h |

**Story E12-S2: Chat ViewModel and logic**

| Task ID | Task | Estimate |
|---|---|---|
| E12-S2-T1 | Implement `ChatViewModel` with `uiState: StateFlow<ChatUiState>` | 3h |
| E12-S2-T2 | Implement `submitPrompt()`: call `EngineClient.submit()`, update state | 2h |
| E12-S2-T3 | Implement streaming token accumulation in `ChatViewModel` | 2h |
| E12-S2-T4 | Implement `cancel()`: call `EngineClient.cancelRequest()` | 1h |
| E12-S2-T5 | Implement error state handling: map `EngineError` to user-readable messages | 2h |
| E12-S2-T6 | Unit tests: submit, stream accumulation, cancel, error mapping | 3h |

**Story E12-S3: Chat screen**

| Task ID | Task | Estimate |
|---|---|---|
| E12-S3-T1 | Implement `ChatScreen` Composable using shared UI components and `ChatViewModel` | 3h |
| E12-S3-T2 | Espresso test: input disabled during inference | 1h |
| E12-S3-T3 | Espresso test: conversation history preserved after screen rotation | 2h |

---

### E13 — Stability and Soak Testing

**Story E13-S1: Stability verification**

| Task ID | Task | Estimate |
|---|---|---|
| E13-S1-T1 | Write continuous inference test harness: submits requests in a loop | 3h |
| E13-S1-T2 | Run 1-hour soak test; capture Profiler memory timeline; assert growth < 50MB | 2h |
| E13-S1-T3 | Run 5-consecutive-kill test: force-stop engine × 5; verify each restart | 1h |
| E13-S1-T4 | Run two-client concurrent test: assert no response mixing | 3h |
| E13-S1-T5 | Document all results with device spec, model, and timestamps | 1h |

---

## Dependency-Linked Execution Order

```
E1 (all stories) →
  E2 (service) →
    E3 (IPC contract) →
      E4 (security + binding) →
        E5 (native runtime) →
          E6 (basic inference) →
            E7-S3 (queue) + E7-S1 (streaming) + E7-S2 (cancel) →
              E8 (sessions) →
                E9 (model management) →
                  E10 (security hardening) →
                    E11 (telemetry) →
                      E13 (stability)

Parallel tracks (once E4 is complete):
  E12-S1 (UI components) — no engine dependency
  E12-S2 + E12-S3 (chat feature) — depends on E4 (EngineClient defined)
```

---

## Definition of Done per Task Type

**Implementation task:**
- Code compiles with zero warnings under strict mode
- No `!!` operator in production code
- All error paths return typed results
- No TODOs without ticket reference
- Passes `detekt` and `lint`
- Manually tested against a target device where applicable

**Unit test task:**
- Test is in the correct module's `test/` source set
- Test is named `<Subject>_<scenario>_<expectedOutcome>` (e.g., `RequestQueue_atCapacity_returnsQueueFull`)
- Test does not use `Thread.sleep()` — uses `runTest` or coroutine test utilities
- Test passes consistently (no flakiness in 5 consecutive runs)

**Instrumented test task:**
- Test runs on a real device (not emulator-only for performance-sensitive tests)
- Device model and Android version documented in test metadata
- Test passes in < 60 seconds (or timeout is justified in comments)

**Acceptance task:**
- All criteria from `MODULE_ACCEPTANCE_CRITERIA.md` for the module are verified
- Evidence is documented (test output, profiler screenshot, or written sign-off)

---

## Blockers and Prerequisite Tasks

| Task | Blocked until |
|---|---|
| E4-S1-T1 (`CallerValidator`) | E3-S1-T1 (AIDL defined) |
| E5-S2-T1 (JNI model load) | E5-S1-T3 (CMake build passes) |
| E6-S2-T1 (InferenceOrchestrator) | E5-S3-T1 (JNI inference works) |
| E7-S1-T1 (Streaming JNI) | E5-S3-T1 (JNI blocking inference works) |
| E7-S3-T4 (Queue wiring) | E6-S2-T3 (EngineServiceImpl wired) |
| E10-S1-T1 (Persistent allowlist) | E4-S1-T2 (Dev allowlist in place) |
| E12-S2-T1 (ChatViewModel) | E4-S3-T1 (EngineClient defined) |
| E13-S1-T1 (Soak test) | E11 complete |

---

## Risk-Heavy Tasks

| Task | Risk | Mitigation |
|---|---|---|
| E5-S1-T2 (CMakeLists.txt for llama.cpp) | NDK version incompatibilities; long build times | Pin NDK version; test build early in isolation |
| E5-S3-T1 (JNI blocking inference) | llama.cpp API changes between versions; memory layout assumptions | Pin llama.cpp commit; read API carefully; start with simplest inference path |
| E7-S1-T1 (Streaming JNI with callback) | JNI callback into Java from native thread is complex; potential JVM crash | Use `AttachCurrentThread`/`DetachCurrentThread` correctly; test in isolation first |
| E10-S2-T1 (Signature verification) | `PackageManager` API differences across API levels 29–35 | Test on API 29, 31, 34 minimum; use compat wrappers |
| E9-S3-T5 (Model hot-swap instrumented test) | Timing-dependent test; model load can be slow | Use a small test model; allow 20s window; retry up to 3 times with delay |

---

## Suggested Ownership Split

**If two engineers:**

| Engineer A | Engineer B |
|---|---|
| E1, E2, E3 (foundation + service) | E1 (shared setup, then standby) |
| E5, E7-S1, E7-S2 (native layer) | E4-S3 (EngineClient) |
| E6, E7-S3 (orchestration + queue) | E12 (chat feature) |
| E8, E9 (sessions + model management) | E10-S4, E11-S2 (security UI + telemetry wiring) |
| E10-S1, E10-S2, E10-S3 (security hardening) | E13 (soak testing and reporting) |

**If one engineer:** Follow the dependency-linked execution order exactly. No parallel work.

---

## Ticket Writing Guidance

Each task in this document becomes one ticket. Ticket fields:

- **Title:** Task ID + task description verbatim (e.g., "E7-S3-T1: Implement RequestQueue with bounded capacity 10")
- **Description:** Reference the MODULE_ACCEPTANCE_CRITERIA.md criteria it satisfies
- **Acceptance test:** Paste the specific acceptance criterion ID (e.g., "Verifies CORE-01")
- **Blockers:** List the Task IDs this ticket depends on
- **Labels:** `module:<name>`, `phase:<number>`, `type:<implementation|test|acceptance>`
- **Estimate:** Hours from this document
- **Definition of Done:** Reference the task type definition in this document
