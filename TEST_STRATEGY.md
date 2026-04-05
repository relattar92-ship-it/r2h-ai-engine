# TEST_STRATEGY.md

---

## Testing Philosophy

1. **Tests prove behavior, not implementation.** Tests assert what the system does, not how it does it internally. Internal refactoring must not require test rewrites.
2. **Failure paths are first-class.** Every error code, every exception path, every disconnect scenario has a test. Happy-path-only test suites are unacceptable.
3. **Tests on real devices for anything involving Android lifecycle, IPC, or native code.** Emulators are acceptable for Kotlin-only logic; they are not acceptable for benchmarks, JNI, or service lifecycle verification.
4. **Test isolation is not negotiable.** No test depends on a file left by another test, a database state, or a running service from a previous test. Each test sets up and tears down its own state.
5. **Performance tests produce documented numbers.** A performance test that does not record device spec, model parameters, and measured values is not a performance test.
6. **Security tests are adversarial.** Security tests attempt to breach the system — they do not merely verify that the happy path works.

---

## Test Pyramid for This Project

```
                    ┌──────────────────┐
                    │  E2E / Manual    │  ← minimal; only critical user flows
                    │  (device, real)  │
                   ┌┴──────────────────┴┐
                   │   Instrumented     │  ← IPC, lifecycle, native, performance
                   │  (device, robo)    │
                  ┌┴────────────────────┴┐
                  │     Unit Tests       │  ← core logic, data classes, repositories
                  │  (JVM, fast, many)   │
                  └──────────────────────┘
```

| Layer | Count target | Runtime target | Runs on |
|---|---|---|---|
| Unit | ≥ 200 | < 30 seconds total | JVM (CI) |
| Instrumented | ≥ 50 | < 15 minutes total | Real device (CI or manual gate) |
| E2E / Manual | ~10 flows | Per release | Real device, human-verified |

---

## Unit Test Priorities

### engine-core

| Subject | Test cases | Framework |
|---|---|---|
| `RequestQueue` | enqueue within capacity; enqueue at capacity; enqueue beyond capacity (QUEUE_FULL); drain order (FIFO); thread safety under concurrent enqueue | JUnit5 + coroutine-test |
| `SessionManager` | get session for new UID; append turn; include history in next prompt; clear session; session isolation between UIDs | JUnit5 + MockK |
| `InferenceOrchestrator` | successful inference returns result; native error mapped to typed error; timeout triggers cancellation | JUnit5 + MockK (mock `NativeInferenceEngine`) |
| `EngineServiceImpl` | unauthorized caller returns error; getVersion returns VERSION; getStatus reflects model state; submitRequest enqueues and calls back | JUnit5 + MockK |

**Coverage target: ≥ 80% line coverage for engine-core**

### engine-api

| Subject | Test cases | Framework |
|---|---|---|
| `InferenceRequest` Parcelable | write/read round-trip; all fields preserved; null fields handled | JUnit5 |
| `InferenceResult` Parcelable | write/read round-trip | JUnit5 |
| `EngineStatus` Parcelable | write/read round-trip | JUnit5 |
| `EngineError` | each enum value has a unique non-zero integer code | JUnit5 |

### security

| Subject | Test cases | Framework |
|---|---|---|
| `CallerValidator` | authorized UID → AUTHORIZED; unauthorized UID → UNAUTHORIZED; UID not in list → UNAUTHORIZED | JUnit5 |
| Rate limiter | 20 requests in window → AUTHORIZED; 21st → RATE_LIMITED; new window resets counter | JUnit5 |
| Allowlist persistence | add entry, serialize, deserialize, assert present; remove entry, assert absent | JUnit5 + mock EncryptedSharedPreferences |

### model-manager

| Subject | Test cases | Framework |
|---|---|---|
| `ModelValidator` | valid SHA-256 → VALID; wrong SHA-256 → CORRUPTED; file not found → FILE_NOT_FOUND | JUnit5 + temp file |
| `ModelManifest` | write, read, assert equality; add model, remove model, assert list | JUnit5 + temp directory |
| `ModelRepository` | getInstalledModels returns correct list; getModelPath for missing model returns null | JUnit5 + mock |

### telemetry

| Subject | Test cases | Framework |
|---|---|---|
| `TelemetryWriter` | write event; read it back; 100 events produce 100 entries; IOException does not throw | JUnit5 + temp directory |
| `TelemetryWriter` rotation | write to 11th file triggers deletion of oldest | JUnit5 + mock clock + temp directory |
| `TelemetryReader` | `getStats()` correct count; correct avg latency from known events | JUnit5 |
| `TelemetryEvent` | no subclass has a field named `prompt`, `response`, or `text` (content guard) | JUnit5 reflection test |

### engine-client (r2h-magician)

| Subject | Test cases | Framework |
|---|---|---|
| `EngineClient` connection | connect sets isConnected; disconnect sets not-connected | JUnit5 + mock ServiceConnection |
| `EngineClient` error wrapping | DeadObjectException wrapped to ENGINE_UNAVAILABLE; RemoteException wrapped | JUnit5 |
| Reconnect backoff | verify 1s, 2s, 4s, 8s, 30s cap sequence | JUnit5 + mock clock |

### feature-chat (r2h-magician)

| Subject | Test cases | Framework |
|---|---|---|
| `ChatViewModel` | submit prompt → state transitions IDLE → LOADING → STREAMING → DONE | JUnit5 + coroutine-test + MockK |
| Token accumulation | 5 tokens streamed → full text assembled correctly | JUnit5 |
| Error mapping | QUEUE_FULL → readable user message; ENGINE_UNAVAILABLE → readable user message | JUnit5 |
| Cancel | `cancel()` calls `EngineClient.cancelRequest()` with correct requestId | JUnit5 + MockK |

---

## Integration Test Priorities

Integration tests verify that multiple modules work together correctly. These run on JVM with real implementations (not mocks) where possible.

| Scenario | Modules involved | Notes |
|---|---|---|
| Model load → inference via NativeInferenceEngine | engine-native + model-manager | Requires real GGUF file; runs on device |
| InferenceOrchestrator → NativeInferenceEngine → result | engine-core + engine-native | Requires device |
| SessionManager includes history in orchestrated prompt | engine-core (SessionManager + InferenceOrchestrator + mock native) | JVM |
| RequestQueue serializes concurrent requests correctly | engine-core (queue + orchestrator + mock native) | JVM |
| ModelDownloader → ModelValidator → ModelManifest pipeline | model-manager | JVM with mock DownloadManager + temp files |

---

## IPC Contract Test Strategy

### Goal
Verify that the AIDL interface behaves correctly across process boundaries, not just within the engine process.

### Approach
These tests install both the engine APK and a test client APK on a real device, then exercise the IPC interface via `InstrumentationRegistry`.

### Test cases

| Test | Expected result |
|---|---|
| Client with correct signature binds to `EngineService` | `IBinder` non-null |
| Client without BIND_ENGINE permission binds | `IBinder` is null |
| Client calls `getVersion()` | Returns `IEngineService.VERSION` (≥ 1) |
| Client calls `getStatus()` before model loaded | Returns `EngineStatus{modelLoaded: false}` |
| Client submits request; engine returns response via callback | Callback `onComplete()` called with non-empty result |
| Client submits request; engine killed mid-inference | Client receives `ENGINE_UNAVAILABLE` error (not crash) |
| Client registers `IBinder.DeathRecipient`; engine is killed | `binderDied()` called within 5 seconds |
| Two clients submit simultaneously; both receive their own responses | Both `onComplete()` called with correct `requestId` |
| AIDL version field is readable from client | `getVersion()` returns expected integer |

### Infrastructure
- A dedicated `testClient` APK in the `engine-api` module's androidTest folder
- Signed with the same debug certificate as the engine app (or separate cert for rejection tests)
- Tests run via `./gradlew :engine-api:connectedAndroidTest` with device attached

---

## Native Bridge Test Strategy

### Goal
Verify JNI functions behave correctly for both success and failure scenarios. Native crashes (SIGSEGV) are treated as test failures of the highest severity.

### Approach
All native bridge tests run as instrumented tests on real Android hardware. Emulators do not accurately represent arm64 behavior or native memory management.

### Test cases

| Test | Expected result | Notes |
|---|---|---|
| `loadModel()` with valid GGUF path | Returns non-null context handle | Requires model on device |
| `loadModel()` with non-existent path | Returns `Result.failure` with error | No native crash |
| `loadModel()` with zero contextSize | Returns `Result.failure` | No native crash |
| `loadModel()` with null pointer equivalent (empty string) | Returns `Result.failure` | No native crash |
| `runInference()` with valid context + short prompt | Returns non-empty string | |
| `runInference()` with invalid context handle (e.g., 0) | Returns `Result.failure` | No native crash |
| `runInferenceStream()` produces tokens | `onToken` callback called ≥ 1 time | |
| `cancelInference()` stops generation | Token count < 5 after cancel call | |
| `unloadModel()` followed by 10 load/unload cycles | RSS after cycle ≤ RSS before + 10MB | Profiler verification |
| Concurrent `runInference()` calls on same context | Second call returns error (not crash) | Concurrency guard |

### Crash detection
- Enable `AddressSanitizer` (ASan) in debug builds for native code
- Any SIGSEGV or SIGABRT in tests → test suite fails immediately; no tolerance

---

## Model Loading and Inference Test Strategy

### Correctness tests

| Test | Method |
|---|---|
| Output is non-empty for a known prompt | Compare output length > 0 |
| Output is deterministic for `temperature=0` | Run same prompt twice; assert outputs identical |
| Output does not contain the system prompt verbatim | Assert system prompt string not present in output |
| Prompt truncation does not cause crash | Submit prompt longer than `contextSize` |
| `maxTokens` limit is respected | Assert output token count ≤ `maxTokens` |

**Note:** Semantic quality of output is not tested (e.g., "is this response helpful"). That is a product evaluation concern, not a unit test concern.

### Performance benchmarks (documented, not gated)

| Metric | Target | Measurement method |
|---|---|---|
| Model load time | < 8 seconds | `System.currentTimeMillis()` before/after `loadModel()` |
| First token latency | < 2 seconds | Timestamp at `submitRequest()` vs first `onToken()` call |
| Tokens per second | > 5 | Token count / total inference time |
| Peak RSS during inference | < 2.5GB | Profiler or `/proc/<pid>/status` |

All benchmarks must be documented with: device make, model, chipset, Android version, model name, model size, quantization level, `contextSize` used.

---

## Android Lifecycle Test Strategy

### EngineService lifecycle

| Scenario | Test |
|---|---|
| Service starts; `startForeground()` called within 5s | Instrumented: measure time from `onStartCommand()` entry to `startForeground()` call |
| Service returns `START_STICKY` | Unit test |
| Service survives screen off + idle (30 min) | Manual test on device |
| Service restarts after `force-stop` | Instrumented: kill process, assert service restarts within 10s |
| Notification remains after process restart | Manual: confirm notification visible post-restart |

### Client lifecycle

| Scenario | Test |
|---|---|
| `EngineClient` disconnects cleanly when host Activity is destroyed | Unit test: simulate `onDestroy()`, assert `isConnected() = false` |
| `EngineClient` does not leak memory when host is destroyed | Instrumented: use LeakCanary in test; destroy and recreate host activity 5 times |
| `ChatViewModel` survives configuration change (screen rotation) | Espresso: rotate device mid-inference; assert state preserved |

---

## Background Service Test Strategy

### Goal
Verify that the engine service is not killed by Android under normal device usage conditions.

### Tests

| Scenario | Expected | Method |
|---|---|---|
| Screen off for 10 minutes | Service still running | `adb shell dumpsys activity services` |
| Doze mode entry | Service still running (foreground service is exempt from Doze network restriction; CPU may be limited) | `adb shell dumpsys deviceidle` force-idle |
| Battery optimization enabled for engine app | Service still running (document that users must disable battery optimization) | Manual + document in README |
| Three other apps opened after engine | Service still running (foreground service has priority) | Manual: open 3 large apps, check dumpsys |

**Note:** The engine cannot guarantee survival under extreme memory pressure on low-RAM devices (< 4GB RAM). Document the minimum device requirement explicitly.

---

## Security Test Strategy

All security tests are adversarial. They attempt to breach the system using the simplest available method.

### Test cases

| Attack vector | Test | Expected result |
|---|---|---|
| Unauthorized app attempts bind | Install APK without BIND_ENGINE permission; call `bindService()` | `IBinder` is null; no exception; no crash |
| Wrong signature app attempts bind | Install APK with BIND_ENGINE permission but wrong signing cert | `IBinder` is null |
| Direct AIDL call from unauthorized UID | Call AIDL method with spoofed UID (not possible from user space — Binder enforces this; test confirms behavior) | UNAUTHORIZED error returned |
| Rate limit bypass | Submit 21 requests within 60s from same UID | 21st request returns RATE_LIMITED |
| Prompt content in logs | Run inference; pull log files; grep for prompt string | Prompt string not found in any log |
| Prompt content in telemetry | Run inference; parse telemetry JSON; check for prompt field | No prompt field in any TelemetryEvent |
| Model file tampering | Replace GGUF file bytes; restart engine | Engine returns LOAD_FAILED_INTEGRITY_CHECK; does not load corrupt model |
| External storage write | Inspect all model file write operations | All writes go to `context.filesDir`, not `getExternalStorageDirectory()` |

---

## Performance and Memory Test Strategy

### Performance gate (required before release)

All measurements documented with device spec.

| Metric | Pass threshold | Fail threshold |
|---|---|---|
| Model load time | < 8s | > 16s |
| First token latency | < 2s | > 5s |
| Tokens/second | > 5 tok/s | < 2.5 tok/s |
| Engine RSS during inference | < 2.5GB | > 3GB |
| Memory growth over 1h soak | < 50MB | > 200MB |
| IPC round-trip (getStatus) | < 5ms | > 20ms |

### Memory leak detection

- Run `loadModel()` / `unloadModel()` cycle 10 times
- Assert RSS after 10th unload ≤ RSS before first load + 10MB
- Use `android.os.Debug.getNativeHeapAllocatedSize()` before and after cycles

### Soak test

- Submit inference requests continuously for 1 hour (2-second gap between completions)
- Monitor: RSS, token latency per request, error rate
- Expected: no memory growth trend; error rate < 0.1%
- Output: plot of RSS vs time; document device and model

---

## Failure Injection Strategy

### Failure injection scenarios

| Injected failure | Expected system behavior | Test type |
|---|---|---|
| Kill engine process mid-inference | Client receives ENGINE_UNAVAILABLE; no client crash | Instrumented |
| Kill engine process during model load | Service restarts; model reloads; state returns to READY | Instrumented |
| Corrupt GGUF file (flip one byte) | ModelValidator returns CORRUPTED; file deleted; engine does not load | Unit + instrumented |
| `DownloadManager` download interrupted | Download resumes or fails gracefully with user notification | Instrumented |
| `IOException` during telemetry write | No exception propagates; engine continues normally | Unit |
| All queue slots occupied (10 in-flight) | 11th request receives QUEUE_FULL immediately | Unit + instrumented |
| Client submits request when engine is in LOADING state | Request rejected with ENGINE_UNAVAILABLE; re-submittable when READY | Instrumented |
| Network unavailable during model download | Download fails; user notified; retry available | Instrumented |

---

## Device Matrix

### Tier 1 — Required for all release tests

| Device | Chipset | RAM | Android version |
|---|---|---|---|
| Pixel 6 or equivalent | Google Tensor G2 | 8GB | Android 13 |
| Samsung Galaxy A54 or equivalent | Exynos 1380 / Snapdragon 778G | 6GB | Android 13 |
| Target benchmark device (Snapdragon 778G class) | Snapdragon 778G | 8GB | Android 12–14 |

### Tier 2 — Best-effort testing

| Device | Chipset | RAM | Notes |
|---|---|---|---|
| Low-RAM device (4GB) | Any | 4GB | OOM behavior validation |
| Android 10 (minSdk) device | Any | 6GB | Minimum SDK compatibility |
| Android 14 device | Any | 8GB | Latest SDK compliance |

### Emulator usage

- Acceptable for: unit test suites, Espresso UI tests, Parcelable round-trip tests
- Not acceptable for: performance benchmarks, JNI tests, foreground service lifetime tests, IPC binding tests

---

## Test Environment Plan

### CI pipeline

- **Unit tests:** Run on every commit on CI (JVM-only); fail build if any test fails
- **Instrumented tests:** Run on device farm (Firebase Test Lab or equivalent) on every PR to `main`
- **Performance tests:** Run manually before each release; results committed to `docs/benchmarks/`
- **Security tests:** Run manually before each release; results committed to `docs/security/`
- **Soak test:** Run manually before each major version; results committed to `docs/stability/`

### Test data

- Development GGUF model: a small (< 500MB) Q4_K_M model placed in test fixtures
- This model must not be committed to git (file size); download script provided in `scripts/setup-test-model.sh`
- SHA-256 of the test model must be committed to git and used in validation tests

---

## Fixture and Mock Strategy

### NativeInferenceEngine mock

Used in `engine-core` unit tests to avoid requiring a real model and device.

```kotlin
class FakeNativeInferenceEngine : NativeInferenceEngine {
    var loadResult: Result<Long> = Result.success(1L)
    var inferenceResult: Result<String> = Result.success("test response")
    var tokenDelay: Long = 0L // millis between tokens
    var cancelled = false

    override suspend fun loadModel(...): Result<Long> = loadResult
    override suspend fun runInferenceStream(ctx, prompt, maxTokens, onToken) {
        val words = (inferenceResult.getOrNull() ?: "").split(" ")
        for (word in words) {
            if (cancelled) break
            delay(tokenDelay)
            onToken(word)
        }
    }
    override fun cancelInference(ctx: Long) { cancelled = true }
    override fun unloadModel(ctx: Long) {}
}
```

### EngineClient mock

Used in `feature-chat` unit tests.

```kotlin
class FakeEngineClient : EngineClient {
    var response: Result<InferenceResult> = Result.success(InferenceResult(...))
    var tokens: List<String> = listOf("Hello", " World")

    override fun submit(request: InferenceRequest, callback: InferenceCallback) {
        coroutineScope.launch {
            tokens.forEach { token -> callback.onToken(request.requestId, token) }
            callback.onComplete(request.requestId, response.getOrNull()!!)
        }
    }
    override fun cancelRequest(requestId: String) {}
    override fun getStatus(): EngineStatus? = EngineStatus(modelLoaded = true, ...)
}
```

### DownloadManager mock

Used in `model-manager` unit tests to simulate download progress without network.

---

## Release Gate Test Suite

Before any version is tagged for release, the following suite must pass in full:

```
[ ] All unit tests pass on CI (zero failures)
[ ] All instrumented tests pass on Tier 1 devices (zero failures)
[ ] IPC contract tests pass: all 9 scenarios
[ ] Native bridge tests pass: all 10 scenarios, zero native crashes
[ ] Security tests pass: all 8 adversarial scenarios
[ ] Performance benchmarks documented: all metrics at or above pass threshold
[ ] 1-hour soak test completed: memory growth < 50MB, error rate < 0.1%
[ ] Content isolation verified: no prompt/response text in any log
[ ] Model integrity check verified: corrupted model rejected
[ ] Two-client concurrent test: no response mixing
```

This gate is evaluated by the A8 (Release Readiness Agent) and requires human approval before tagging.

---

## Known Testing Limitations

1. **llama.cpp inference determinism:** Output may vary slightly between runs even at temperature=0, depending on llama.cpp version and hardware floating-point behavior. Tests should not assert exact output strings; they should assert output length, absence of crash, and structural properties.

2. **Binder UID spoofing:** It is not possible to spoof a Binder UID from user space on an unrooted device. The test for "call with unauthorized UID" is effectively a test that only apps with the correct signing certificate can bind, which is verified by the signature-level permission mechanism.

3. **Doze behavior is hardware-dependent:** Android Doze behavior varies across OEM implementations. The foreground service exemption is standardized, but CPU scheduling in Doze is not. Soak tests should be conducted on a stock Android device, not an OEM-modified device, for consistent results.

4. **Memory profiling accuracy:** `getNativeHeapAllocatedSize()` reflects the allocator's view, not the kernel's view. For precise RSS tracking, `adb shell cat /proc/<pid>/status | grep VmRSS` is more accurate. Both methods should be used.

5. **Firebase Test Lab limitations:** Firebase Test Lab device availability is not guaranteed. Tier 1 devices must be physically owned for release gate testing. Cloud device farms are acceptable for per-PR instrumented test runs.

6. **Emulator JNI limitations:** JNI tests on emulators may pass on x86_64 builds but fail on arm64 devices due to floating-point differences and different memory alignment behavior. Never treat emulator JNI test results as representative of device behavior.
