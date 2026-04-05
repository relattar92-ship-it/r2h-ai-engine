# ARCHITECTURE_MAP.md

---

## System Overview

The r2h-ai-engine system is composed of a central Android engine application and one or more Android client applications. The engine hosts the LLM inference runtime and model. Clients bind to the engine over Android IPC (Binder/AIDL) and submit inference requests. No cloud infrastructure is involved in the inference path.

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Android Device                               │
│                                                                     │
│  ┌──────────────────────────────────────────────────────────────┐  │
│  │              R2H AI Engine App (engine process)              │  │
│  │                                                              │  │
│  │   ┌───────────┐  ┌──────────────┐  ┌──────────────────┐    │  │
│  │   │  engine-  │  │ engine-core  │  │  engine-native   │    │  │
│  │   │   api     │  │(orchestrator)│  │  (JNI/llama.cpp) │    │  │
│  │   │(IPC layer)│  │              │  │                  │    │  │
│  │   └─────┬─────┘  └──────┬───────┘  └────────┬─────────┘    │  │
│  │         │               │                    │              │  │
│  │   ┌─────▼───────────────▼────────────────────▼──────────┐  │  │
│  │   │                model-manager                         │  │  │
│  │   │        (download · validate · store · serve)         │  │  │
│  │   └──────────────────────────────────────────────────────┘  │  │
│  │                                                              │  │
│  │   ┌──────────────────┐  ┌──────────────────────────────┐   │  │
│  │   │    security      │  │         telemetry             │   │  │
│  │   │(caller validation│  │  (local structured logging)   │   │  │
│  │   │ permission check)│  │                               │   │  │
│  │   └──────────────────┘  └──────────────────────────────┘   │  │
│  └──────────────────────────────────────────────────────────────┘  │
│                            ▲        ▲                               │
│                    Binder IPC    Binder IPC                         │
│                            │        │                               │
│  ┌─────────────────────┐   │   ┌────┴────────────────────────┐     │
│  │  Client App A       │───┘   │  Client App B               │     │
│  │  (uses engine-api)  │       │  (uses engine-api)           │     │
│  └─────────────────────┘       └────────────────────────────┘     │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

---

## Major Apps and Modules

### Engine App (`app` module)

**Role:** Process host, UI shell, foreground service launcher.

**Responsibilities:**
- Hosts `EngineService` (foreground service, persists across client lifecycles)
- Provides engine status UI: model loaded/loading/error, active clients, memory usage
- Triggers model download via model-manager (user-initiated)
- Displays foreground notification (required by Android)
- Starts the service on device boot (optional, via `BOOT_COMPLETED` receiver)

**Does not own:** Inference logic, IPC protocol definition, model storage logic.

---

### `engine-api` Module

**Role:** Public SDK. The only module client apps import.

**Responsibilities:**
- Defines all AIDL interfaces (`IEngineService`, `IInferenceCallback`)
- Defines all data classes exchanged over IPC (`InferenceRequest`, `InferenceResult`, `EngineStatus`)
- Provides `EngineClient` — the Kotlin class client apps use to connect, submit requests, and disconnect
- Handles connection lifecycle: bind, rebind on disconnect, exponential backoff
- Exposes health check: `isEngineAvailable()`, `getEngineStatus()`

**Does not own:** Implementation of any interface. Model management. Security logic.

**Distribution:** Published as an AAR. Client app developers add it as a Gradle dependency.

---

### `engine-core` Module

**Role:** Inference orchestration layer.

**Responsibilities:**
- Implements `IEngineService` AIDL interface
- Maintains the request queue (bounded, priority-aware)
- Manages per-client session context (conversation history, config)
- Dispatches requests to `engine-native` for actual inference
- Returns results to clients via `IInferenceCallback`
- Handles request cancellation when client disconnects
- Enforces queue limits, timeouts, and per-client rate limits

**Does not own:** Native model loading, IPC binding logic, UI, model storage.

---

### `engine-native` Module

**Role:** JNI bridge to the native inference runtime (llama.cpp).

**Responsibilities:**
- Wraps llama.cpp C API in JNI
- Exposes `NativeInferenceEngine` Kotlin class with: `loadModel()`, `infer()`, `cancelInfer()`, `unloadModel()`
- Manages native context lifecycle (creation, destruction)
- Handles token streaming callbacks from native to Kotlin
- Reports native errors with typed error codes

**Does not own:** Request queuing, session context, IPC, model file management.

**Native dependency:** llama.cpp (pinned version, built as `.so` via CMake). Must target `arm64-v8a` as minimum; `x86_64` for emulator support is optional.

---

### `model-manager` Module

**Role:** Model lifecycle management.

**Responsibilities:**
- Tracks available models (local only — no cloud catalog in v1)
- Downloads model files from a configured URL (user-initiated only)
- Validates downloaded files against SHA-256 hash
- Stores models in app-internal storage (`/data/data/<engine-package>/models/`)
- Provides model metadata: name, size, quantization, loaded status
- Handles model deletion
- Supports model hot-swap: notify engine-core to unload old, load new

**Does not own:** Inference, IPC, security validation.

---

### `security` Module

**Role:** IPC caller validation and permission enforcement.

**Responsibilities:**
- Validates calling app UID on every IPC call
- Checks `r2h.permission.BIND_ENGINE` permission for binding
- Optionally: maintains a per-UID allowlist (configurable)
- Logs rejected caller attempts to telemetry (UID only, no content)
- Signs and verifies capability tokens if capability-gating is added later

**Does not own:** Permission declaration (that lives in `app` manifest), inference, model management.

---

### `telemetry` Module

**Role:** Internal structured logging.

**Responsibilities:**
- Writes structured log entries to local storage (`/data/data/<engine-package>/telemetry/`)
- Tracks: inference latency, token counts, queue depth, model load time, error codes, client UID (not content)
- Provides a log rotation strategy (max 10MB, rotate on overflow)
- Exposes a read API for the `app` module to display stats in engine UI

**Does not own:** Any business logic. Telemetry is a passive sink — it receives events, it does not produce them.

**Hard constraint:** Never logs prompt text, response text, or any user-generated content.

---

## Data Flow Between Engine and Client Apps

### Standard Inference Request Flow

```
Client App
  │
  ├─ EngineClient.submit(InferenceRequest)
  │         │
  │         └─► [Binder IPC] ──► EngineService.infer(request, callback)
  │                                      │
  │                              security.validateCaller(uid)
  │                                      │
  │                              engine-core.RequestQueue.enqueue(request)
  │                                      │
  │                              engine-core.InferenceExecutor.run(request)
  │                                      │
  │                              engine-native.NativeInferenceEngine.infer(prompt)
  │                                      │
  │                              [llama.cpp generates tokens]
  │                                      │
  │                              [token callback] ──► engine-core
  │                                      │
  │                              [IPC callback] ──► IInferenceCallback.onToken(token)
  │                                      │
  │         ◄── IInferenceCallback.onComplete(result) ◄──────────────────┘
  │
  └─ Client renders result
```

### Health Check Flow

```
Client App
  │
  ├─ EngineClient.getStatus()
  │         │
  │         └─► [Binder IPC] ──► EngineService.getStatus()
  │                                      │
  │                              Returns EngineStatus{
  │                                modelLoaded: true,
  │                                modelName: "phi-3.5-mini-q4",
  │                                queueDepth: 2,
  │                                memoryUsageMB: 1840
  │                              }
  │         ◄──────────────────────────────────────────
  └─ Client displays status or gates feature
```

---

## IPC Design Choice

**Decision: Android Binder (AIDL)**
**Rejected alternatives:**
- `localhost HTTP server:` fragile in Android background, restricted in some Android versions, higher latency
- `ContentProvider:` designed for data, not streaming inference calls
- `Messenger:` simpler but does not support concurrent multi-client callbacks cleanly
- `Socket (Unix domain):` requires root or special permissions on modern Android

**Rationale:**
AIDL over Binder is the canonical Android IPC mechanism. It supports:
- Strongly-typed interfaces with version management
- Concurrent multi-client binding natively
- Death recipient registration (`IBinder.linkToDeath`) for disconnect detection
- Transaction security via Binder UID checking
- Large payload support via `SharedMemory` (Android 8.1+) for token streams

**AIDL Interface Version Strategy:**
- AIDL interfaces carry a version field: `interface IEngineService { const int VERSION = 1; ... }`
- New methods are added with `@nullable` results and default implementations in the stub
- Old methods are never removed or renamed — they may be deprecated but must remain functional
- Client SDK checks version compatibility on bind and warns if engine is older

---

## Security Boundaries

```
┌────────────────────────────────────────────────────────────────┐
│  Security Boundary 1: Process Boundary                         │
│  Engine app runs in its own Linux UID and process.             │
│  Client apps run in separate Linux UIDs.                       │
│  Binder enforces UID isolation automatically.                  │
└────────────────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────────────────┐
│  Security Boundary 2: IPC Permission                           │
│  Only apps holding r2h.permission.BIND_ENGINE (signature-level)│
│  can bind to EngineService.                                    │
│  Apps without this permission cannot receive an IBinder.       │
└────────────────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────────────────┐
│  Security Boundary 3: Per-call UID Validation                  │
│  Even with binding permission, each AIDL call validates        │
│  Binder.getCallingUid() against an allowlist.                  │
│  Rejected calls receive an error code, not a crash.            │
└────────────────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────────────────┐
│  Security Boundary 4: Model File Integrity                     │
│  Model files stored in app-internal storage (not world-readable)│
│  Hash verified before every model load.                        │
│  Corrupted or unverified models are not loaded.                │
└────────────────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────────────────┐
│  Security Boundary 5: Content Isolation                        │
│  Inference content (prompts, responses) is never logged,       │
│  never written to shared storage, never transmitted.           │
│  Content exists only in JVM heap / native heap during inference│
│  and in the client app's memory after delivery.                │
└────────────────────────────────────────────────────────────────┘
```

---

## Runtime Lifecycle

### Engine Process Lifecycle

```
Device Boot (optional)
  │
  ├─ BOOT_COMPLETED BroadcastReceiver (if configured)
  │         └─► startForegroundService(EngineService)

User opens Engine App (primary path)
  │
  ├─ MainActivity.onCreate()
  │         └─► startForegroundService(EngineService)

EngineService.onCreate()
  ├─ Initialize telemetry sink
  ├─ Initialize security module
  ├─ Initialize request queue
  └─ Start model load (async)

EngineService.onStartCommand()
  └─ startForeground(notificationId, notification)  ← must happen within 5s

Model load sequence (async on IO dispatcher):
  ├─ model-manager: resolve model path
  ├─ model-manager: validate SHA-256
  ├─ engine-native: NativeInferenceEngine.loadModel(path, config)
  ├─ [native] llama.cpp: load weights into memory
  └─ engine-core: set state = READY, notify bound clients

Client binds:
  ├─ onBind(intent) called
  ├─ security.validateCaller(callingUid)
  ├─ register IBinder.DeathRecipient for client
  └─ return IEngineService.Stub binder

Client disconnects (graceful):
  ├─ onUnbind() or DeathRecipient.binderDied()
  ├─ engine-core: cancel any in-flight request for this client
  ├─ engine-core: remove client session
  └─ if no clients bound + idle timeout: optionally unload model from memory

Engine app process killed (OOM):
  ├─ Service is declared START_STICKY
  ├─ Android restarts service automatically
  └─ [restart follows model load sequence above]
```

---

## Background Processing Boundaries

| Operation | Allowed in Background | Mechanism |
|---|---|---|
| Serve inference requests from bound clients | Yes | Foreground service |
| Model download | Yes, user-initiated | Foreground service + DownloadManager |
| Telemetry write | Yes | Coroutine on IO dispatcher |
| Model hash validation | Yes | Coroutine on IO dispatcher |
| Send network request for model metadata | Only from model-manager, user-initiated | Foreground service |
| Sending telemetry off-device | Never | Prohibited |
| Starting inference without a bound client | No | No-op; engine waits for clients |

---

## Model Loading Lifecycle

```
State: NO_MODEL
  │
  └─► User triggers download in Engine App UI
            │
            ▼
        State: DOWNLOADING
        model-manager: download model file to temp path
        model-manager: show download progress to UI
            │
            ▼
        State: VALIDATING
        model-manager: compute SHA-256 of downloaded file
        model-manager: compare against expected hash
        │
        ├─ FAIL ──► delete temp file
        │           notify UI: "Download corrupted, retry"
        │           State: NO_MODEL
        │
        └─ PASS ──► move file from temp to models/ directory
                    │
                    ▼
                State: LOADING
                engine-native: NativeInferenceEngine.loadModel(path, params)
                [native] allocate model context
                [native] load weights from mmap
                │
                ├─ FAIL ──► return native error code
                │           State: LOAD_ERROR
                │           UI: show error with error code
                │
                └─ PASS ──►
                            State: READY
                            Notify all bound clients: engine ready
                            Begin accepting inference requests
```

---

## Failure and Recovery Paths

### Failure: Engine Process Killed by Android OOM

```
Trigger: Android kills engine process under memory pressure

Client side:
  ├─ IPC call throws DeadObjectException
  ├─ EngineClient catches exception
  ├─ EngineClient triggers reconnect (exponential backoff: 1s, 2s, 4s, max 30s)
  └─ Returns error to caller with code ENGINE_UNAVAILABLE

Engine side:
  ├─ START_STICKY: Android restarts EngineService
  ├─ Service goes through full startup lifecycle
  ├─ Model reloaded from disk (fast if OS has file cached in page cache)
  └─ Ready to accept new bindings
```

### Failure: Model File Corrupted

```
Trigger: SHA-256 validation fails on model file at load time

├─ engine-native returns LOAD_FAILED_INTEGRITY_CHECK
├─ engine-core sets state = LOAD_ERROR
├─ All pending requests rejected with INFERENCE_UNAVAILABLE
├─ UI notified: "Model integrity check failed"
├─ model-manager deletes corrupted file
└─ User prompted to re-download
```

### Failure: Inference Timeout

```
Trigger: Inference call exceeds configured timeout (default: 60s)

├─ engine-core cancels inference request
├─ engine-native.cancelInfer() called
├─ [native] llama.cpp generation aborted
├─ IInferenceCallback.onError(INFERENCE_TIMEOUT) sent to client
└─ Queue slot freed for next request
```

### Failure: Queue Full

```
Trigger: Request submitted when queue is at capacity (default: 10)

├─ engine-core returns QUEUE_FULL error immediately (no queuing)
├─ IInferenceCallback.onError(QUEUE_FULL) sent to client
└─ Client SDK surfaces error to caller — client decides retry logic
```

### Failure: Client Disconnects During Inference

```
Trigger: Client process dies mid-inference

├─ DeathRecipient.binderDied() fires in engine process
├─ engine-core: cancel in-flight request for this client UID
├─ engine-native.cancelInfer() called
├─ Session context for this client cleared
└─ Queue slot freed — inference stops generating tokens
```

---

## Version Compatibility Strategy

| Component | Versioning approach |
|---|---|
| AIDL interface | Integer version field in interface. Additive only. Min supported: current-1. |
| engine-api AAR | Semantic versioning. Minor: new methods. Major: breaking changes (rare). |
| Model format | GGUF version tracked in model metadata. Engine validates format version on load. |
| Engine app | Standard Android app versioning. Engine checks client SDK version on bind. |
| Native library | llama.cpp commit hash pinned in `CMakeLists.txt`. Updated intentionally only. |

**Compatibility rule:** A client built against engine-api v1.2 must work against an engine running AIDL v1 or v2. Engine must not reject clients built against an older SDK minor version.

---

## Scaling Roadmap

| Phase | Scope | Target |
|---|---|---|
| v1 | Single model, single engine, text-only inference | 1-3 client apps |
| v2 | Multiple models (hot-swap), streaming tokens, session persistence | 5-10 client apps |
| v3 | Per-client model assignment, model marketplace, capability tokens | Open developer ecosystem |
| v4 | OEM system app integration, hardware acceleration hooks (NPU/GPU) | OEM partnerships |

**Assumption:** Scaling beyond v2 requires Play Store distribution of the engine app and a formal developer program. This is not a technical problem — it is a product and business decision.

---

## Technical Debt Watchlist

| Item | Risk | When to address |
|---|---|---|
| llama.cpp CPU-only (no GPU/NPU acceleration) | Inference speed on mid-range hardware may be insufficient | v2: evaluate NNAPI, Vulkan, or GPU-accelerated runtime |
| Single model context in engine-native | Cannot serve different models to different clients simultaneously | v2: multi-context support |
| In-memory request queue (non-persistent) | Requests lost on engine restart | v2: optional persistent queue for non-interactive use cases |
| No formal allowlist management UI | Security module allowlist is hardcoded or config-file driven | v2: engine UI for managing authorized client apps |
| AIDL callback on arbitrary thread | Client callbacks arrive on Binder thread pool — clients must handle threading | Document clearly; provide a thread-safe wrapper in engine-api |
| No model update delta mechanism | Full model re-download required for updates (multi-GB) | v3: differential model updates |
| Telemetry is local-only | No visibility into fleet-wide performance or errors | v3: optional opt-in telemetry upload (with explicit user consent) |
