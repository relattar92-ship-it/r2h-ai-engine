# MODULE_ACCEPTANCE_CRITERIA.md

---

## Acceptance Strategy Overview

Every module has acceptance criteria that are:
- **Behavioral:** observable actions or outputs, not internal implementation details
- **Verifiable:** can be confirmed by a test, a profiler output, or an `adb` command
- **Binary:** each criterion is met or not met — no partial credit

A module is not "done" until every must-have behavior is present and every acceptance criterion is confirmed. Criteria marked `[RELEASE BLOCKER]` prevent any release if unmet.

Test evidence requirements are listed per module. Where a manual verification step is acceptable, it is stated explicitly. Preference is always an automated test.

---

## Engine App (`app` module)

### Purpose
Host the engine process. Start and maintain the foreground service. Provide a minimal management UI. Bridge between system events and engine internals.

### Must-Have Behaviors

1. The foreground service starts and posts a persistent notification within 5 seconds of `onStartCommand()`
2. The service process survives device idle for at least 30 minutes
3. The service restarts automatically after being killed (verified by `START_STICKY`)
4. The notification channel is created before any notification is posted
5. `MainActivity` displays the current engine state in real time
6. The service starts from `MainActivity` without requiring the user to take a secondary action

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| APP-01 | `EngineService.onStartCommand()` calls `startForeground()` within 5000ms | Instrumented test measuring time from `onStartCommand()` entry to `startForeground()` call |
| APP-02 | Notification is visible in Android status bar after service start | Manual verification on target device |
| APP-03 | Service appears in `adb shell dumpsys activity services` output 30 minutes after screen off | Manual test with stopwatch |
| APP-04 | Service restarts within 10 seconds of `adb shell am force-stop <package>` | Manual test with `adb shell` timing |
| APP-05 | `MainActivity` shows "Service running" state within 2 seconds of service start | Espresso UI test |
| APP-06 | No ANR occurs during service start or model load [RELEASE BLOCKER] | StrictMode enabled in debug build; no ANR dialog observed |
| APP-07 | Service returns `START_STICKY` from `onStartCommand()` | Unit test on `EngineService` |
| APP-08 | Notification channel is created with correct importance level | Instrumented test inspecting `NotificationManager` |

### Failure Conditions

- Service does not appear in `dumpsys` after app close → foreground service not correctly started
- ANR dialog appears during startup → blocking call on main thread
- Notification not visible → channel misconfigured or `startForeground()` not called

### Test Evidence Required

- Unit test: `EngineService` returns `START_STICKY`; notification ID is non-zero
- Instrumented test: service is running 5 seconds after `MainActivity.onCreate()`
- Manual: device idle 30 minutes; service still running

---

## `engine-api` Module

### Purpose
Define the complete public contract for IPC between the engine and all client apps. This is a pure interface module — no implementation logic belongs here.

### Must-Have Behaviors

1. All AIDL interfaces compile without errors or warnings
2. All Parcelable data classes implement `Parcelable` correctly
3. All data classes serialize and deserialize identically via Binder
4. The module builds as a standalone AAR with no dependency on any engine-internal module
5. A client app can import the AAR and call all methods without importing anything else
6. The `VERSION` constant is an integer, starting at 1, and documented in a changelog

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| API-01 | `engine-api` module builds as AAR with zero errors and zero warnings | `./gradlew :engine-api:assembleRelease` succeeds |
| API-02 | `engine-api` has no dependency on `engine-core`, `engine-native`, `model-manager`, `security`, or `telemetry` in its `build.gradle.kts` | Dependency graph inspection; module-guard lint rule |
| API-03 | All Parcelable classes survive a write/read round-trip over a `Parcel` | Unit tests: write each Parcelable to a Parcel, read back, assert all fields equal |
| API-04 | A test client project imports only `engine-api` and compiles | Smoke test in a minimal throwaway project |
| API-05 | `IEngineService.aidl` contains a `VERSION` field and it is `>= 1` | Code inspection; unit test asserting `IEngineService.VERSION >= 1` |
| API-06 | `IInferenceCallback` methods are declared `oneway` [RELEASE BLOCKER] | AIDL file inspection |
| API-07 | No `InferenceRequest` or `InferenceResult` field contains prompt or response content logged anywhere | Code search: grep for `Log.*request.prompt`, `Log.*result.text` — must return nothing |

### Failure Conditions

- Any AIDL method removed or renamed without major version increment → breaking change
- Parcelable round-trip fails → data corruption on IPC boundary
- `engine-api` imports internal module → client apps forced to depend on internals

### Test Evidence Required

- Unit tests for all Parcelable classes
- Build success of `engine-api` AAR
- Smoke test client project

---

## `engine-core` Module

### Purpose
Orchestrate all inference work. Own the request queue, session management, timeout enforcement, and result dispatch. The only module that calls `engine-native`.

### Must-Have Behaviors

1. Receives an `InferenceRequest` and dispatches it to `engine-native` correctly
2. Enforces a bounded request queue (capacity = 10); returns `QUEUE_FULL` when exceeded
3. Enforces per-request timeout (60 seconds); cancels inference and returns `INFERENCE_TIMEOUT`
4. Maintains per-client session context (conversation history)
5. Clears session on client disconnect
6. Dispatches token callbacks to the caller during streaming inference
7. Returns typed error codes — never throws across the IPC boundary
8. All inference work runs on `Dispatchers.IO`, never on the main thread

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| CORE-01 | `RequestQueue.enqueue()` returns `QUEUE_FULL` when 10 requests are already queued | Unit test: enqueue 11 requests with a blocked executor; assert 11th returns `QUEUE_FULL` |
| CORE-02 | A request exceeding 60 seconds is cancelled; caller receives `INFERENCE_TIMEOUT` | Unit test with a mock native engine that never completes |
| CORE-03 | `SessionManager` stores conversation history and includes it in subsequent prompts | Unit test: two requests from same client; assert second request prompt includes first exchange |
| CORE-04 | Session is cleared after `unregisterClient()` call | Unit test: register, submit, unregister; assert `SessionManager.getSession()` returns empty |
| CORE-05 | No method in `engine-core` calls `Dispatchers.Main` | Code inspection; Lint rule detecting `withContext(Dispatchers.Main)` in this module |
| CORE-06 | `engine-core` does not import `app` module [RELEASE BLOCKER] | Module-guard lint rule |
| CORE-07 | `IInferenceCallback.onError()` is called for every failure path with a non-`NONE` error code | Unit tests covering each error path: queue full, timeout, native error, unauthorized |
| CORE-08 | Token callback is dispatched for each generated token during streaming | Unit test with mock native engine; assert callback count equals token count |

### Failure Conditions

- Exception thrown across IPC boundary → client crashes
- Queue not bounded → memory exhaustion under concurrent load
- Session not cleared on disconnect → context leak between clients
- Main thread blocked during inference → ANR

### Test Evidence Required

- Unit tests for `RequestQueue`, `SessionManager`, `InferenceOrchestrator`
- All error paths have corresponding test cases
- Coverage ≥ 80% for `engine-core`

---

## `engine-native` Module

### Purpose
Own the JNI bridge to llama.cpp. Load models, run inference, stream tokens, cancel inference. No other module may call JNI directly.

### Must-Have Behaviors

1. Loads a GGUF model file from a given path into native memory
2. Runs inference given a fully constructed prompt string
3. Streams tokens via a callback during generation
4. Cancels in-progress inference cleanly
5. Unloads model and frees all native memory
6. Returns typed errors for all failure cases — no native exceptions leak to Kotlin

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| NATIVE-01 | `loadModel()` returns a non-null context handle for a valid GGUF file | Instrumented test on device with a valid model file |
| NATIVE-02 | `loadModel()` returns `Result.failure` for a non-existent path | Unit test with a fake path |
| NATIVE-03 | `loadModel()` returns `Result.failure` for a file that is not GGUF format | Instrumented test with a corrupt/wrong file |
| NATIVE-04 | `runInference()` produces non-empty output for a short known prompt | Instrumented test: assert result string length > 0 |
| NATIVE-05 | `runInferenceStream()` calls `onToken` at least once before completing | Instrumented test: assert callback invoked |
| NATIVE-06 | `cancelInference()` stops token generation within 2 token cycles | Instrumented test: start inference, cancel after first token, assert total tokens < 5 |
| NATIVE-07 | After `unloadModel()`, native memory is freed (no leak) | Instrumented test: load/unload 10 times; measure RSS before first and after last; delta < 10MB |
| NATIVE-08 | All JNI functions return error codes (not crash) when given null/invalid inputs | Instrumented test with null model path, zero context size, invalid context handle |
| NATIVE-09 | Inference runs on `Dispatchers.IO`, not main thread | Lint check; assert thread name in test |
| NATIVE-10 | Model load time < 8 seconds on Snapdragon 778G class device for a 3B Q4_K_M model [RELEASE BLOCKER] | Instrumented benchmark test; result documented with device spec |
| NATIVE-11 | Inference produces > 5 tokens/second after first token on same hardware [RELEASE BLOCKER] | Instrumented benchmark |

### Failure Conditions

- Native crash (SIGSEGV or SIGABRT) in any tested scenario → unacceptable, no exceptions
- Memory leak after `unloadModel()` → OOM over time
- Inference cannot be cancelled → user cannot abort long-running requests

### Test Evidence Required

- Instrumented tests on device (not emulator) for all criteria
- Benchmark results documented with device make/model/chipset
- Memory profile screenshot from Android Studio Profiler attached to benchmark commit

---

## `model-manager` Module

### Purpose
Manage the lifecycle of model files: download, validate, store, and activate. No other module accesses model files directly.

### Must-Have Behaviors

1. Downloads a model file from a given URL with progress reporting
2. Validates SHA-256 of downloaded file before making it available
3. Stores models in app-internal storage only (not shared external storage)
4. Provides a metadata manifest of installed models
5. Supports model hot-swap without engine restart
6. Deletes corrupted files automatically after failed validation

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| MM-01 | Download progress is reported as a `StateFlow<DownloadProgress>` updating at least once per 5% increment | Unit test with a mock `DownloadManager`; assert flow emits ≥ 20 updates for a 100-unit download |
| MM-02 | `validateModel()` returns `VALID` for a known-good file | Unit test with a pre-computed SHA-256 |
| MM-03 | `validateModel()` returns `CORRUPTED` for a file with one byte flipped | Unit test with deliberately altered file |
| MM-04 | Corrupted file is deleted from storage after `CORRUPTED` result | Unit test: assert file does not exist after validation failure |
| MM-05 | Model files are stored in `context.filesDir` path, not `Environment.getExternalStorageDirectory()` [RELEASE BLOCKER] | Code inspection; Lint rule blocking `getExternalStorageDirectory()` usage in this module |
| MM-06 | `getInstalledModels()` returns correct list after install and after delete | Unit test with file system mock |
| MM-07 | `ModelManifest` survives process restart (persisted to disk, not memory-only) | Unit test: write manifest, clear in-memory state, reload from disk, assert equality |
| MM-08 | Model hot-swap completes without a gap > 15 seconds in engine availability | Instrumented test: swap model while client submits requests; measure gap |

### Failure Conditions

- Model written to external storage → security violation
- Corrupted model left on disk → engine crashes on load
- Manifest not persisted → model list lost on restart

### Test Evidence Required

- Unit tests for `ModelDownloader`, `ModelValidator`, `ModelManifest`, `ModelSwitcher`
- Instrumented test for hot-swap on device

---

## `security` Module

### Purpose
Validate every IPC caller. Enforce the allowlist. Rate-limit requests. Provide signature verification. This module has no UI, no network access, and no business logic beyond security enforcement.

### Must-Have Behaviors

1. Validates calling app UID against an allowlist on every AIDL call
2. Returns `UNAUTHORIZED` error for any caller not in the allowlist — does not crash, does not serve
3. Validates caller's signing certificate against a stored trusted certificate
4. Enforces rate limit of 20 requests/minute per caller UID
5. Persists allowlist to `EncryptedSharedPreferences`
6. Logs rejected callers to `telemetry` (UID + method name only — no content)

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| SEC-01 | An authorized caller UID returns `ValidationResult.AUTHORIZED` [RELEASE BLOCKER] | Unit test |
| SEC-02 | An unauthorized caller UID returns `ValidationResult.UNAUTHORIZED` [RELEASE BLOCKER] | Unit test |
| SEC-03 | `onBind()` returns `null` for unauthorized caller [RELEASE BLOCKER] | Instrumented test: install test APK with wrong signing cert; assert bind returns null |
| SEC-04 | Every AIDL method checks caller UID before executing any logic [RELEASE BLOCKER] | Code review: confirm `CallerValidator.validate()` is first call in every method |
| SEC-05 | 21st request within 60 seconds from same UID returns `RATE_LIMITED` | Unit test: mock 21 calls within window |
| SEC-06 | Allowlist survives process restart (stored in `EncryptedSharedPreferences`) | Unit test: write allowlist, reinitialize module, assert entry present |
| SEC-07 | Signature verification rejects app with different signing certificate | Instrumented test with two test APKs signed with different keys |
| SEC-08 | `security` module does not import `engine-core`, `engine-native`, or `model-manager` [RELEASE BLOCKER] | Module-guard lint rule |
| SEC-09 | Rejected caller event is logged to telemetry with UID and method name only — no prompt/response content | Unit test: inspect telemetry event fields; assert `promptText` field does not exist |

### Failure Conditions

- Any AIDL method is callable without UID validation → unauthorized data access
- Allowlist not persisted → allowlist lost on restart; all clients locked out or open
- Rate limit not enforced → denial-of-service from a single client

### Test Evidence Required

- Unit tests covering all `ValidationResult` outcomes
- Instrumented test for signature-based rejection
- Security sign-off artifact (per AGENTS.md A5)

---

## `telemetry` Module

### Purpose
Write structured operational log events to local storage. Read-only API for the `app` module to display stats. No network access, no user content.

### Must-Have Behaviors

1. Writes `TelemetryEvent` entries to newline-delimited JSON files in internal storage
2. Never writes prompt text, response text, or any user-generated content
3. Rotates log files daily; retains maximum 10 files; deletes oldest on overflow
4. All writes are non-blocking (fire-and-forget on `Dispatchers.IO`)
5. A write failure never propagates an exception to the caller
6. `TelemetryReader` returns correct aggregated stats

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| TEL-01 | After 100 `InferenceCompleted` events, exactly 100 entries appear in log file | Unit test |
| TEL-02 | No log entry contains a `prompt` or `response` field [RELEASE BLOCKER] | Unit test: inspect all `TelemetryEvent` subclasses; assert absence of user content fields |
| TEL-03 | Log file rotates when a new calendar day begins | Unit test with a mocked clock |
| TEL-04 | When 11 log files exist, the oldest is deleted before a new one is created | Unit test with file system mock |
| TEL-05 | A simulated `IOException` during write does not throw from `TelemetryWriter.write()` | Unit test: mock file write to throw; assert no exception propagates |
| TEL-06 | `TelemetryReader.getStats()` returns correct `inferenceCount` and `avgLatencyMs` | Unit test with known events |
| TEL-07 | Telemetry writes do not block the calling thread (write time < 1ms from caller perspective) | Unit test with timing assertion |
| TEL-08 | `telemetry` module has no dependencies on other project modules except data classes from `engine-api` | Dependency graph inspection |

### Failure Conditions

- User content logged → privacy violation [RELEASE BLOCKER]
- Exception propagated from write failure → engine crashes on telemetry call
- Log files grow unbounded → internal storage exhaustion

### Test Evidence Required

- Unit tests for `TelemetryWriter` and `TelemetryReader`
- Grep sweep confirming no user content fields in any `TelemetryEvent` class

---

## `engine-client` Module (r2h-magician)

### Purpose
Provide `EngineClient` — the only class Magician features use to interact with the engine. Manage the service connection lifecycle, callbacks, and reconnection logic.

### Must-Have Behaviors

1. Binds to `EngineService` and returns a live connection
2. Detects engine death and triggers reconnection automatically
3. Exposes typed methods for all engine operations
4. Surfaces typed errors to callers — no raw `RemoteException` or `DeadObjectException` escaping
5. Disconnects cleanly when the host component is destroyed

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| EC-01 | `EngineClient.connect()` successfully binds to a running `EngineService` | Instrumented test on device with both apps installed |
| EC-02 | `EngineClient.isConnected()` returns `false` after `disconnect()` | Unit test with mock `ServiceConnection` |
| EC-03 | `EngineClient` detects `DeadObjectException` and begins reconnect within 1 second | Instrumented test: force-stop engine; assert reconnect attempt logged within 1s |
| EC-04 | Reconnect uses exponential backoff: 1s, 2s, 4s, 8s, cap at 30s | Unit test with mock connection factory; assert retry intervals |
| EC-05 | `submit()` returns `Result.failure(EngineError.ENGINE_UNAVAILABLE)` when not connected | Unit test: call submit before connect; assert error |
| EC-06 | `engine-client` does not import `engine-core`, `engine-native`, `model-manager`, `security`, or `telemetry` | Dependency graph inspection |
| EC-07 | No raw `RemoteException` or `DeadObjectException` is exposed to callers [RELEASE BLOCKER] | Code inspection: all catch blocks wrap exceptions into typed `EngineError` |

### Failure Conditions

- Client crashes on engine death → `DeadObjectException` not caught
- No reconnect → client permanently disconnected after transient engine restart
- Internal engine module imported → tight coupling, defeats module boundary

### Test Evidence Required

- Unit tests for connection lifecycle and error wrapping
- Instrumented test for reconnection on real devices

---

## `feature-chat` Module (r2h-magician)

### Purpose
Implement the chat UI and interaction logic. Submit text prompts to the engine and display streaming responses.

### Must-Have Behaviors

1. Sends a text prompt to the engine via `EngineClient`
2. Displays tokens as they stream in from the engine
3. Disables input while inference is in progress
4. Displays an error message when the engine returns an error
5. Allows cancelling an in-progress inference
6. Maintains conversation history display between messages

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| CHAT-01 | User types a prompt and taps send; response begins appearing within 3 seconds | Manual test on target device |
| CHAT-02 | Tokens appear incrementally in the response area, not all at once | Manual test: observe streaming behavior |
| CHAT-03 | Input field is disabled while a response is being generated | Espresso UI test |
| CHAT-04 | Tapping cancel stops the streaming response | Instrumented test: cancel after first token; assert stream stops |
| CHAT-05 | An engine error (e.g., `QUEUE_FULL`) is displayed to the user as a readable message, not a stack trace | UI test with mock `EngineClient` returning error |
| CHAT-06 | Conversation history is preserved across configuration change (screen rotation) | Espresso test: submit prompt, rotate, assert message still visible |
| CHAT-07 | `feature-chat` does not import `engine-core` or any engine-internal module | Dependency inspection |

### Failure Conditions

- Input not disabled during inference → concurrent submissions
- Crash on error → unhandled exception in UI layer
- History lost on rotation → ViewModel not used or not configured correctly

### Test Evidence Required

- Unit tests for ViewModel state management
- Espresso tests for input disabling, error display, rotation
- Manual test for streaming visual behavior

---

## `feature-voice` Module (r2h-magician)

### Purpose
Implement voice input (speech-to-text) and voice output (text-to-speech) for the Magician app. No cloud APIs.

### Must-Have Behaviors

1. Records audio and transcribes it to text using on-device `SpeechRecognizer`
2. Submits transcription to the engine as a text prompt
3. Reads the response aloud using on-device `TextToSpeech`
4. Handles microphone permission correctly (requests if not granted)
5. Handles `SpeechRecognizer` errors gracefully (displays error, does not crash)
6. Does not use any cloud speech or TTS API

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| VOICE-01 | Speaking a short phrase produces a transcription in the UI within 3 seconds | Manual test on target device |
| VOICE-02 | Transcription is submitted to the engine automatically without a second user action | Manual test |
| VOICE-03 | Engine response is read aloud on completion | Manual test |
| VOICE-04 | `SpeechRecognizer` error codes are displayed as readable messages, not raw integer codes | UI test with mock `SpeechRecognizer` returning `ERROR_NETWORK` |
| VOICE-05 | No outbound network traffic to any speech/TTS endpoint during voice interaction | Network profiler inspection during a voice interaction session |
| VOICE-06 | Microphone permission is requested with a rationale dialog on first use | Espresso test |
| VOICE-07 | `feature-voice` does not import `engine-core` or any engine-internal module | Dependency inspection |

### Failure Conditions

- Cloud API called for speech → privacy violation [RELEASE BLOCKER]
- Crash on `SpeechRecognizer` error → unhandled exception
- No permission rationale → Play Store policy violation

### Test Evidence Required

- Manual tests on device for voice flow
- Network profiler capture showing zero outbound speech API calls
- Unit tests for error message mapping

---

## `ui` Module (r2h-magician)

### Purpose
Shared UI components (design system) used across `feature-chat`, `feature-voice`, and `app`.

### Must-Have Behaviors

1. Provides reusable Composable components: `MessageBubble`, `InputBar`, `ErrorBanner`, `LoadingIndicator`
2. All components have defined light and dark theme variants
3. All interactive components handle accessibility (content descriptions, touch target size ≥ 48dp)

### Acceptance Criteria

| ID | Criterion | Verification |
|---|---|---|
| UI-01 | All shared components render without crash in preview and at runtime | Screenshot tests (Paparazzi or equivalent) |
| UI-02 | Touch targets for all interactive elements ≥ 48dp × 48dp | Accessibility scanner or manual measurement |
| UI-03 | All components pass automated accessibility scan (TalkBack compatibility) | `AccessibilityChecks` in Espresso tests |
| UI-04 | `ui` module does not import `engine-api` or any engine module | Dependency inspection |

### Failure Conditions

- Composable crash in production → rendering failure
- Touch target < 48dp → accessibility violation

### Test Evidence Required

- Screenshot tests for light/dark themes
- Espresso accessibility check on all interactive components

---

## Cross-Module Acceptance Criteria

These criteria span multiple modules and must be verified as a system.

| ID | Criterion | Verification |
|---|---|---|
| CROSS-01 | No module imports a dependency outside its declared boundary graph [RELEASE BLOCKER] | Module-guard lint rule runs on every build |
| CROSS-02 | End-to-end inference (client submit → engine infer → client receive) completes without crash | Instrumented end-to-end test on real device |
| CROSS-03 | Engine survives 5 consecutive force-stops and restarts correctly each time | Manual test with `adb shell am force-stop` |
| CROSS-04 | Two client apps bound simultaneously each receive their own responses without interference | Instrumented test: bind two `EngineClient` instances, submit requests, assert no response mixing |
| CROSS-05 | Engine process death is handled by client without client crashing [RELEASE BLOCKER] | Instrumented test: kill engine mid-inference; assert client receives error, not crash |
| CROSS-06 | Prompt and response content is not present in any log file after an inference cycle | Manual check: run inference, `adb pull` internal storage logs, grep for known prompt |

---

## Non-Functional Acceptance Criteria

| ID | Criterion | Target | Verification |
|---|---|---|---|
| NF-01 | Model load time | < 8 seconds | Benchmarked on Snapdragon 778G class device |
| NF-02 | First token latency | < 2 seconds after request submitted | Measured in instrumented test |
| NF-03 | Sustained tokens/sec | > 5 tokens/second | Measured over a 200-token generation |
| NF-04 | Engine RSS | < 2.5GB during inference | Android Studio Profiler during benchmark |
| NF-05 | IPC round-trip overhead | < 5ms excluding inference | Measured with timestamps in instrumented test |
| NF-06 | Memory growth over 1-hour soak test | < 50MB | Profiler timeline |
| NF-07 | Engine cold start to first accepted IPC call | < 15 seconds | Measured in instrumented test from `startForegroundService()` to first successful `getStatus()` |

---

## Release Blocking Failures

Any of the following prevents release:

1. `IInferenceCallback` methods are not declared `oneway` in AIDL
2. Any module imports a dependency outside its declared boundary
3. Prompt or response content appears in any log file
4. Model files are written to external shared storage
5. Any AIDL call path is reachable without caller UID validation
6. Engine app causes `DeadObjectException` to propagate uncaught to a client
7. Performance targets (NF-01 through NF-07) missed by > 50% with no documented hardware exception
8. Security sign-off not issued by A5 agent role

---

## Acceptance Checklist Summary

```
Engine App:    APP-01 through APP-08
engine-api:    API-01 through API-07
engine-core:   CORE-01 through CORE-08
engine-native: NATIVE-01 through NATIVE-11
model-manager: MM-01 through MM-08
security:      SEC-01 through SEC-09
telemetry:     TEL-01 through TEL-08
engine-client: EC-01 through EC-07
feature-chat:  CHAT-01 through CHAT-07
feature-voice: VOICE-01 through VOICE-07
ui:            UI-01 through UI-04
Cross-module:  CROSS-01 through CROSS-06
Non-functional: NF-01 through NF-07
```

Total criteria: 82 items. All must be met before release. Release blockers (marked `[RELEASE BLOCKER]`) must be met before any version is tagged.
