# IMPLEMENTATION_ROADMAP.md

---

## Roadmap Objective

Define the exact sequence in which the R2H AI Ecosystem is built, module by module, layer by layer, so that at no point in the project is there ambiguity about what should be built next, what depends on what, or what is safe to defer.

This document governs build order. It is not a timeline estimate. Sprint mapping is in `SPRINT_DELIVERY_PLAN.md`.

---

## Delivery Principles

1. **Depth before breadth.** A working vertical slice (service starts → model loads → one inference call succeeds → client receives response) beats a wide shallow implementation with stubs throughout.
2. **IPC contract is locked before implementation begins.** No module implements anything that crosses a process boundary until the AIDL interface is defined, versioned, and reviewed.
3. **Engine app is self-contained and testable before any client app work starts.** The client does not unblock the engine — the engine unblocks the client.
4. **No security module is a stub at any point past Phase 2.** Caller validation is not "added later" — it is wired in during the first binding implementation.
5. **Nothing is "working enough." Something is either done per MODULE_ACCEPTANCE_CRITERIA.md or it is not done.**
6. **Streaming, voice, and advanced client features are deferred until the core inference path is stable and acceptance-tested.**

---

## Execution Assumptions

- One or two engineers total (assumption: small team). Where tasks reference "ownership split," see ENGINEERING_TASK_BREAKDOWN.md.
- `r2h-ai-engine` and `r2h-magician` are separate Android projects in separate repositories (or separate root projects). They share `engine-api` as a published AAR or local Maven artifact.
- llama.cpp will be integrated as a git submodule or vendored source, compiled via CMake through the Android NDK.
- Target device for initial development and benchmarking: mid-range hardware minimum, Snapdragon 778G class or equivalent.
- No CI/CD pipeline is assumed in Phase 0. Basic CI is added in Phase 1. Full CI gate is added in Phase 6.
- GGUF model used for development: a Q4_K_M quantized model at 3B parameter class (e.g., Phi-3.5-mini or equivalent). Exact model identity is a product decision, not an engineering blocker.
- `r2h-magician` development begins no earlier than Phase 2, when the engine-api AIDL contract is defined.

---

## Phase 0: Repo and Build Baseline

**Goal:** Both projects build, lint, and pass empty test suites. No implementation code exists yet.

### r2h-ai-engine

- [ ] Initialize Android project with Kotlin DSL Gradle
- [ ] Configure all 7 modules: `app`, `engine-api`, `engine-core`, `engine-native`, `model-manager`, `security`, `telemetry`
- [ ] Set `minSdk = 29`, `targetSdk = latest stable`
- [ ] Add Gradle module dependency graph matching the boundary rules in CLAUDE.md
- [ ] Configure Gradle to enforce module boundaries (custom Lint rules or module-guard plugin — see Engineering Task Breakdown)
- [ ] Add KotlinX Serialization, Coroutines, AndroidX Core, Lifecycle as pinned dependencies
- [ ] Add CMake build configuration stub in `engine-native` (no native source yet)
- [ ] Confirm build passes with `./gradlew assembleDebug`
- [ ] Add empty unit test suites to all modules; confirm `./gradlew test` passes
- [ ] Add `detekt` or `ktlint` configured in strict mode
- [ ] Add `.editorconfig` and code style enforcement
- [ ] Commit and tag: `v0.0.1-scaffold`

### r2h-magician

- [ ] Initialize Android project with Kotlin DSL Gradle
- [ ] Configure all 5 modules: `app`, `engine-client`, `feature-chat`, `feature-voice`, `ui`
- [ ] Set `minSdk = 29`, `targetSdk = latest stable`
- [ ] Add dependency placeholder for `engine-api` (local Maven or file dependency — to be resolved in Phase 2)
- [ ] Confirm build passes
- [ ] Commit and tag: `v0.0.1-scaffold`

### Exit Criteria — Phase 0

- Both projects build without errors or warnings in strict mode
- All modules exist with correct Gradle configurations
- Module boundary graph is documented and enforced at build level
- No implementation code exists — only structure and configuration

---

## Phase 1: Engine App Bootstrapping

**Goal:** The engine app starts, displays a status screen, and runs a foreground service that Android does not kill within 10 minutes of screen-off.

### engine app (`app` module)

- [ ] Implement `EngineService` as a foreground service
  - Calls `startForeground()` within 5 seconds of `onStartCommand()`
  - Uses `ServiceCompat.startForeground()` for API compatibility
  - Returns `START_STICKY` from `onStartCommand()`
  - Notification channel created on first run
  - Persistent notification with title and status text
- [ ] Declare `EngineService` in `AndroidManifest.xml`
  - `android:process=":engine"` — runs in dedicated process
  - `android:exported="true"` — required for client binding
  - `android:foregroundServiceType` declared (type: `dataSync` or `specialUse` depending on Play Store policy review — **flag as assumption**)
- [ ] Implement `MainActivity` (minimal)
  - Starts `EngineService` on create
  - Displays engine state: service running / not running
  - No model loading yet
- [ ] Implement `BOOT_COMPLETED` receiver (optional, but declare as deferred — see "What Must Not Be Built Early")
- [ ] Declare `FOREGROUND_SERVICE` and `POST_NOTIFICATIONS` permissions

### Verification targets for Phase 1

- `adb shell dumpsys activity services` shows `EngineService` running after app close
- Notification visible in status bar with correct channel
- Service survives 10 minutes of device idle (verify with `adb shell dumpsys deviceidle`)

### Exit Criteria — Phase 1

- `EngineService` starts, posts notification, survives idle without being killed
- `MainActivity` shows real-time service state
- Zero Kotlin compiler warnings
- Unit tests: service starts with correct notification ID and channel; service returns `START_STICKY`

---

## Phase 2: IPC Contract and Client Binding

**Goal:** Define the complete AIDL interface. A client app can bind to the engine, verify the connection, and disconnect. No inference yet.

### engine-api module

- [ ] Define `IEngineService.aidl`
  - `getVersion()` returns `int`
  - `getStatus()` returns `EngineStatus` parcelable
  - `submitRequest(InferenceRequest request, IInferenceCallback callback)` — skeleton only, not implemented
  - `cancelRequest(String requestId)` — skeleton only
  - `registerClient(String clientId)` — skeleton only
  - `unregisterClient(String clientId)` — skeleton only
- [ ] Define `IInferenceCallback.aidl`
  - `onToken(String requestId, String token)` — one-way
  - `onComplete(String requestId, InferenceResult result)` — one-way
  - `onError(String requestId, int errorCode, String message)` — one-way
- [ ] Define all Parcelable data classes
  - `InferenceRequest`: requestId, prompt, maxTokens, temperature, clientId
  - `InferenceResult`: requestId, text, tokenCount, latencyMs
  - `EngineStatus`: modelLoaded, modelName, queueDepth, memoryUsageMb, engineVersion
  - `EngineError`: NONE, QUEUE_FULL, INFERENCE_TIMEOUT, ENGINE_UNAVAILABLE, UNAUTHORIZED, INTERNAL_ERROR
- [ ] Set `VERSION = 1` constant in `IEngineService`
- [ ] Publish `engine-api` as local Maven artifact

### engine-core module (binding implementation)

- [ ] Implement `IEngineService.Stub` in `EngineServiceImpl`
  - `getVersion()`: returns `IEngineService.VERSION`
  - `getStatus()`: returns static `EngineStatus` with `modelLoaded = false`
  - All other methods: return `EngineError.ENGINE_UNAVAILABLE` — no stubs, no TODOs without ticket reference
- [ ] Wire `EngineServiceImpl` into `EngineService.onBind()`

### security module (first implementation)

- [ ] Implement `CallerValidator`
  - `validate(callingUid: Int): ValidationResult`
  - For Phase 2: allowlist is hardcoded to `r2h-magician` UID range for development (document this explicitly as a temporary measure with TODO ticket reference)
  - Returns `AUTHORIZED` or `UNAUTHORIZED`
- [ ] Wire `CallerValidator` into `EngineService.onBind()`
  - Return `null` from `onBind()` for unauthorized callers — do not throw
- [ ] Wire `CallerValidator` into every AIDL method in `EngineServiceImpl` via `Binder.getCallingUid()`

### engine-client module (r2h-magician)

- [ ] Implement `EngineClient`
  - `connect()`: binds to `EngineService` via explicit intent
  - `disconnect()`: unbinds, cancels any pending callbacks
  - `isConnected(): Boolean`
  - `getStatus(): EngineStatus?`
  - Registers `ServiceConnection` and `IBinder.DeathRecipient`
  - Reconnect with exponential backoff on `binderDied()`: 1s, 2s, 4s, 8s, max 30s
- [ ] Declare `r2h.permission.BIND_ENGINE` in `r2h-magician` manifest (must hold the permission to bind)
- [ ] Declare `r2h.permission.BIND_ENGINE` in `r2h-ai-engine` manifest with `protectionLevel="signature"`

### Exit Criteria — Phase 2

- Client app binds to engine and receives a valid `IBinder`
- Unauthorized caller (test APK not signed with correct cert) receives `null` from `onBind()`
- `EngineClient.getStatus()` returns `EngineStatus{modelLoaded: false}` from a live engine
- `EngineClient` handles `DeadObjectException` and reconnects automatically (tested by force-stopping engine during test)
- AIDL interface version is `1`, documented in `engine-api` changelog
- engine-api AAR builds and is importable into a clean client project

---

## Phase 3: Basic Inference Path

**Goal:** A client submits a prompt. The engine runs inference. The client receives the complete response text (non-streaming). The path is functional end-to-end on a real device.

### engine-native module

- [ ] Add llama.cpp as a git submodule under `engine-native/src/main/cpp/llama.cpp`
- [ ] Write `CMakeLists.txt`
  - Targets `arm64-v8a` minimum
  - Compiles llama.cpp with appropriate Android NDK flags
  - Links the resulting `.so` into the module
- [ ] Implement C++ JNI file: `engine_jni.cpp`
  - `Java_*_loadModel(JNIEnv*, jobject, jstring modelPath, jint contextSize)` → `jlong` (native context pointer)
  - `Java_*_runInference(JNIEnv*, jobject, jlong ctx, jstring prompt, jint maxTokens)` → `jstring` (full response, blocking)
  - `Java_*_unloadModel(JNIEnv*, jobject, jlong ctx)` → `void`
  - All functions validate input pointers before use
  - All native allocations freed in `unloadModel`
- [ ] Implement `NativeInferenceEngine.kt`
  - `loadModel(modelPath: String, contextSize: Int): Result<Long>`
  - `runInference(nativeCtx: Long, prompt: String, maxTokens: Int): Result<String>`
  - `unloadModel(nativeCtx: Long)`
  - Uses `Dispatchers.IO` for all JNI calls
  - Returns `Result.failure` with typed error on any JNI exception

### model-manager module

- [ ] Implement `ModelRepository`
  - `getInstalledModels(): List<ModelMetadata>`
  - `getActiveModel(): ModelMetadata?`
  - `getModelPath(modelId: String): String?`
  - Reads model metadata from a local JSON manifest in internal storage
- [ ] Implement `ModelMetadata` data class: id, name, path, sizeBytes, sha256, quantization
- [ ] Place a test GGUF model file in `assets/` for development (not production — this is removed before release)

### engine-core module

- [ ] Implement `InferenceOrchestrator`
  - Receives `InferenceRequest` from `EngineServiceImpl`
  - Constructs full prompt string (system prompt + user prompt)
  - Calls `NativeInferenceEngine.runInference()`
  - Returns `InferenceResult` or typed error
  - Runs on `Dispatchers.IO`
- [ ] Implement `EngineState` sealed class: `Idle`, `Loading`, `Ready`, `Inferring`, `Error`
- [ ] Wire model load into `EngineService.onCreate()`: load active model on service start
- [ ] Implement `submitRequest()` in `EngineServiceImpl`
  - Validates caller UID
  - Creates `InferenceRequest`
  - Dispatches to `InferenceOrchestrator`
  - Returns result via `IInferenceCallback.onComplete()`
  - For Phase 3: synchronous (no queue yet — Phase 4 adds the queue)

### Exit Criteria — Phase 3

- Start engine app → model loads within 8 seconds → `EngineStatus.modelLoaded = true`
- Client submits prompt → engine runs inference → client receives complete response text
- Verified on a real device (not emulator only)
- `runInference()` benchmark documented: hardware, model, context size, tokens/sec
- Memory usage stays below 2.5GB RSS during inference (verified with Android Studio Profiler)
- `unloadModel()` frees native memory (no leak in load/unload cycle)

---

## Phase 4: Streaming, Cancellation, and Session Control

**Goal:** Tokens are delivered to the client as they are generated. Inference can be cancelled mid-generation. Per-client session context is maintained across requests.

### engine-native module

- [ ] Add token streaming callback to JNI
  - `Java_*_runInferenceStream(JNIEnv*, jobject, jlong ctx, jstring prompt, jint maxTokens, jobject tokenCallback)` → `void`
  - `tokenCallback` is a Java object with method `onToken(String token): Boolean` (returning false cancels generation)
- [ ] Implement cancellation
  - `Java_*_cancelInference(JNIEnv*, jobject, jlong ctx)` → `void`
  - Sets a native flag checked at each token generation step
- [ ] Update `NativeInferenceEngine.kt`
  - `runInferenceStream(ctx: Long, prompt: String, maxTokens: Int, onToken: (String) -> Boolean)`
  - `cancelInference(ctx: Long)`

### engine-core module

- [ ] Implement `RequestQueue`
  - Bounded FIFO queue, capacity = 10
  - Thread-safe (`Channel<InferenceJob>` or `ArrayBlockingQueue`)
  - `enqueue(job: InferenceJob): EnqueueResult` — returns `QUEUE_FULL` immediately if at capacity
  - `start()`: launches coroutine to drain queue sequentially on `Dispatchers.IO`
- [ ] Implement `InferenceJob` data class: requestId, request, callback reference, callerUid, enqueuedAt
- [ ] Implement `SessionManager`
  - Per-client session: conversation history, system prompt, config overrides
  - `getSession(clientUid: Int): Session`
  - `clearSession(clientUid: Int)`
  - Session cleared when client `unregisterClient()` or `binderDied()`
- [ ] Update `InferenceOrchestrator` to use `RequestQueue` and `SessionManager`
- [ ] Implement timeout enforcement: cancel inference if not completed within 60s

### engine-api (IPC update)

- [ ] `IInferenceCallback.onToken()` is already declared — wire it to streaming tokens
- [ ] Increment `VERSION` to `2` if any AIDL signature changed; document in changelog

### Exit Criteria — Phase 4

- Token-by-token delivery verified via client callback: first token received in < 2 seconds
- Cancellation tested: calling `cancelRequest()` stops token delivery within 2 token generation cycles
- Queue full behavior: 11th request receives `QUEUE_FULL` error, not a crash or silent drop
- Session context: second request from same client includes conversation history
- Session cleared on client disconnect: verified by inspecting `SessionManager` state

---

## Phase 5: Model Management

**Goal:** Users can download a model from a URL, see download progress, validate it, and switch to it without restarting the engine.

### model-manager module

- [ ] Implement `ModelDownloader`
  - Uses Android `DownloadManager` for background download
  - Reports progress via `StateFlow<DownloadProgress>`
  - Cancels download on user request
  - Saves file to `filesDir/models/<modelId>.gguf`
- [ ] Implement `ModelValidator`
  - `validate(path: String, expectedSha256: String): ValidationResult`
  - Reads file in chunks; computes SHA-256 incrementally
  - Returns `VALID`, `CORRUPTED`, `FILE_NOT_FOUND`
- [ ] Implement `ModelSwitcher`
  - `switchModel(newModelId: String): Result<Unit>`
  - Waits for current inference to complete (max 60s wait)
  - Calls `NativeInferenceEngine.unloadModel()`
  - Calls `NativeInferenceEngine.loadModel(newPath)`
  - Notifies all bound clients of model switch via `getStatus()` polling (no push event in Phase 5)
- [ ] Implement `ModelManifest` (local JSON in internal storage)
  - Tracks installed models, their metadata, active model ID
  - Updated atomically (write to temp file, rename)

### app module (UI for model management)

- [ ] Add model management screen to `MainActivity`
  - List of installed models with size, quantization
  - Download button with URL input (development placeholder)
  - Download progress bar
  - Activate button for installed models
  - Delete button for non-active models

### Exit Criteria — Phase 5

- Download a GGUF model from a URL, verify progress is shown, verify file appears in internal storage
- SHA-256 validation passes for a known-good file
- SHA-256 validation fails for a deliberately corrupted file (file is deleted, user notified)
- Model switch completes while engine continues to serve requests: no gap > 15 seconds
- `ModelManifest` survives app restart (persisted correctly)

---

## Phase 6: Security Hardening

**Goal:** The security model is production-grade. No caller can bypass validation. Allowlist management is real, not hardcoded.

### security module

- [ ] Replace development hardcoded allowlist with a persistent allowlist backed by `EncryptedSharedPreferences`
- [ ] Implement signature verification
  - Retrieve calling app's signing certificate via `PackageManager`
  - Compare against stored trusted certificates
  - Reject if certificate does not match
- [ ] Implement per-method UID check in every AIDL method (not just `onBind()`)
- [ ] Implement rejection logging in `telemetry`: log caller UID and method name, not content
- [ ] Implement rate limiting per caller UID: max 20 requests/minute
- [ ] Add allowlist management API in `EngineServiceImpl`: `addTrustedClient(uid, cert)`, `revokeTrustedClient(uid)` — accessible only from engine app's own UID

### app module (security management UI)

- [ ] Add trusted client management screen
  - List of trusted clients with package name and UID
  - Add/revoke controls

### CI/CD gate

- [ ] Run OWASP dependency-check on all modules
- [ ] Add Lint rule: no `android:exported="true"` component without explicit permission declared

### Exit Criteria — Phase 6

- Test APK with wrong signature: `onBind()` returns `null`
- Revoked client: AIDL calls return `UNAUTHORIZED` error
- Rate limit: 21st request in 60 seconds returns `RATE_LIMITED` error
- Security sign-off from `AGENTS.md` A5 agent role issued as written artifact
- OWASP check passes with no HIGH or CRITICAL CVEs in production dependencies

---

## Phase 7: Telemetry and Stability

**Goal:** The engine records structured operational data locally. The data is useful for debugging and performance analysis. The engine is stable under sustained load.

### telemetry module

- [ ] Implement `TelemetryEvent` sealed class
  - `InferenceCompleted(requestId, tokenCount, latencyMs, modelId)`
  - `InferenceError(requestId, errorCode, callerUid)`
  - `ModelLoaded(modelId, loadTimeMs, memorySizeMb)`
  - `ModelUnloaded(modelId)`
  - `CallerRejected(callerUid, methodName, reason)`
  - `EngineStarted(timestamp, engineVersion)`
  - `EngineStopped(reason)`
- [ ] Implement `TelemetryWriter`
  - Writes events to newline-delimited JSON in `filesDir/telemetry/`
  - File rotation: new file per day, max 10 files, delete oldest on overflow
  - All writes on `Dispatchers.IO`
  - Writes are fire-and-forget; failures are swallowed silently (telemetry must never crash the engine)
- [ ] Implement `TelemetryReader` (for `app` module UI)
  - `getRecentEvents(count: Int): List<TelemetryEvent>`
  - `getStats(): TelemetryStats` (inference count, avg latency, error rate)

### Stability

- [ ] Add `ANRWatchDog` or equivalent (detect and log main thread stalls; do not crash)
- [ ] Soak test: run engine under continuous inference load for 1 hour; verify no memory growth
- [ ] Verify engine survives 5 simulated OOM kills and restarts correctly each time

### app module

- [ ] Add stats screen: show inference count, average latency, error rate from telemetry

### Exit Criteria — Phase 7

- After 100 inference calls, telemetry log contains 100 `InferenceCompleted` entries
- No telemetry entry contains prompt or response text
- Memory growth under sustained load: < 50MB over 1 hour soak test
- Engine restarts correctly after 5 consecutive force-stops
- Telemetry files rotate correctly when max file count is exceeded

---

## Phase 8: Voice and Advanced Client Features

**Goal:** R2H Magician supports voice input. Voice transcription is handled on-device. The engine serves both chat and voice inference paths.

**Precondition:** Phases 1–7 must be complete and acceptance-tested before Phase 8 begins.

### feature-voice module (r2h-magician)

- [ ] Integrate on-device speech-to-text (Android `SpeechRecognizer` API — no cloud)
- [ ] Implement `VoiceInputManager`
  - Start/stop recording
  - Transcribe to text
  - Pass transcription to `EngineClient.submitRequest()`
- [ ] Implement text-to-speech for responses (Android `TextToSpeech` API — no cloud)
- [ ] Add voice interaction UI to `feature-voice`

### engine side (if needed)

- Evaluate whether voice transcription should run in the engine process or in the client app
- **Assumption:** For Phase 8, transcription runs in the client app (Magician), not the engine. Engine only receives text prompts.

### Exit Criteria — Phase 8

- Voice input → transcription → inference → spoken response works end-to-end on device
- Voice path does not use any cloud API
- Response latency (voice in to voice out) < 8 seconds for a short prompt on target hardware
- Feature-voice module does not import engine-core or any engine-internal module

---

## Dependency Map

```
Phase 0 (scaffold)
  │
  └── Phase 1 (engine service)
          │
          └── Phase 2 (AIDL + binding)
                  │
                  ├── Phase 3 (inference path)
                  │       │
                  │       └── Phase 4 (streaming + queue + session)
                  │               │
                  │               └── Phase 5 (model management)
                  │                       │
                  │                       └── Phase 6 (security hardening)
                  │                               │
                  │                               └── Phase 7 (telemetry + stability)
                  │                                       │
                  │                                       └── Phase 8 (voice)
                  │
                  └── r2h-magician client development (begins after Phase 2)
```

---

## Critical Path

The following sequence has zero slack. Any delay in these items delays everything downstream:

1. AIDL interface definition (Phase 2) — nothing can be implemented in parallel without this
2. JNI model load working (Phase 3) — blocks all inference work
3. `RequestQueue` implementation (Phase 4) — blocks stability and concurrent client testing
4. Security hardening sign-off (Phase 6) — blocks release readiness

---

## What Must Not Be Built Early

| Item | Reason |
|---|---|
| `BOOT_COMPLETED` auto-start | Play Store scrutiny; increases battery impact; add only if user explicitly opts in — Phase 7 at earliest |
| Cloud fallback inference | Contradicts core value proposition; blocks privacy claim |
| Multi-model simultaneous contexts | Native memory complexity; defer to post-Phase 7 |
| Model marketplace or catalog API | Product decision not made; no backend exists |
| OEM system app integration | Requires OEM relationships; not an engineering task |
| Cross-app shared context | High security complexity; defer until base security model is proven |
| Feature-voice | Depends on a stable engine (Phases 1–7) and a functional chat path |
| Fine-tuning / LoRA adapter loading | Out of scope for v1 and v2 |

---

## Exit Criteria Summary

| Phase | Exit Signal |
|---|---|
| 0 | Both projects build cleanly; no implementation code |
| 1 | `EngineService` survives idle without being killed |
| 2 | Client binds to engine; unauthorized caller rejected |
| 3 | End-to-end inference works on real device; benchmark documented |
| 4 | Streaming works; cancellation works; queue enforces limit |
| 5 | Model download, validate, and hot-swap verified |
| 6 | Security sign-off issued; all unauthorized paths tested |
| 7 | Telemetry logs correct events; 1-hour soak test passes |
| 8 | Voice path works end-to-end without cloud |

---

## Final Sequencing Verdict

Do not attempt to parallelize Phase 1, 2, and 3. Each phase's exit criteria must be verified before the next phase begins. The only safe parallelism is:

- `r2h-magician` engine-client development can begin in parallel with Phase 3 engine work, because the IPC contract (Phase 2) is already fixed.
- `feature-chat` UI work can begin in parallel with Phase 4, using mock `EngineClient` responses.
- Telemetry event definitions (Phase 7 data model) can be written during Phase 5 without risk.

Everything else is sequential. This project's failure mode is premature feature work on an unstable core. The roadmap is ordered to prevent that.
