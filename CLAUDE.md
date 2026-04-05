# CLAUDE.md — AI Agent Operating Manual for r2h-ai-engine

This file is the permanent operating instruction for all AI coding agents working on this repository.
Read it fully before making any changes. Do not skip sections.

---

## Project Overview

**Repository:** `r2h-ai-engine`
**Type:** Android multi-module project
**Role:** Local AI inference engine for Android. Acts as a shared "brain" that client Android apps bind to via IPC to perform on-device AI inference.
**Language:** Kotlin (primary), C/C++ (native inference layer via JNI)
**Build system:** Gradle (Kotlin DSL preferred)
**Min SDK:** 29 (Android 10)
**Target SDK:** Latest stable

---

## Product Goal

Deliver a stable, production-grade Android service that:
1. Loads and manages a local LLM (GGUF format via llama.cpp)
2. Exposes a versioned AIDL interface for client app binding
3. Serves concurrent inference requests from multiple client apps
4. Provides a developer SDK (engine-api AAR) that abstracts all engine interaction
5. Runs indefinitely as a foreground service without being killed

---

## Technical Goal

- Minimal API surface: engine-api must be simple enough to integrate in < 30 minutes
- AIDL-first IPC: no localhost servers, no HTTP, no WebSocket — Android native binding only
- Memory discipline: engine holds the model, clients hold nothing
- Fail-safe by design: clients must never crash when the engine is unavailable
- Version-safe: AIDL interface must never break existing callers when updated

---

## Architecture Principles

1. **Strict module boundaries.** No module may import from another module outside its declared dependency graph. Violation is a build error, not a convention.
2. **Engine is the authority.** All model state, inference state, and session state lives in the engine process. Clients are stateless consumers.
3. **IPC contract is public API.** Treat every AIDL method as a public API. Additions are allowed. Removals and signature changes are breaking and forbidden without a major version increment.
4. **Foreground service is non-negotiable.** The engine must run as a foreground service with a persistent notification. Background-only operation will be killed by Android.
5. **No cloud calls from the engine.** The engine process must never make outbound network calls except for model downloads, and only from the model-manager module with explicit user action.
6. **Telemetry is internal only.** No telemetry data leaves the device. The telemetry module writes to local structured logs only.
7. **Security by default.** All IPC bindings must be validated. Unregistered callers must be rejected silently (return error, do not crash).

---

## Coding Standards

### General

- All Kotlin code must compile with zero warnings under strict mode
- No `!!` (non-null assertion) in production code — handle nulls explicitly
- No `lateinit` unless the variable is guaranteed initialized before any access (document why)
- No `runBlocking` in production code — use suspend functions and coroutine scopes
- No `GlobalScope` — all coroutines must be tied to a lifecycle-aware scope
- All public functions must have explicit return types
- All error paths must return a typed result (`Result<T>`, sealed class, or explicit error callback) — never throw across module boundaries

### Kotlin Coroutines

- Use `Dispatchers.IO` for file and native JNI calls
- Use `Dispatchers.Default` for CPU-intensive computation
- Never block the main thread — no `Thread.sleep`, no blocking IO on `Dispatchers.Main`
- All coroutine scopes must be cancelled on lifecycle end

### Native (C/C++)

- All JNI functions must validate input pointers before dereferencing
- All native memory allocated in JNI must be explicitly freed — no assumption of GC
- Native crashes are unrecoverable — wrap JNI calls with exception handling where possible

### Naming

- AIDL interfaces: `I<Name>` (e.g., `IEngineService`, `IInferenceCallback`)
- Services: `<Name>Service` (e.g., `EngineService`)
- Repositories: `<Name>Repository`
- Use cases / interactors: `<Verb><Noun>UseCase`
- Constants: `UPPER_SNAKE_CASE` in a companion object or top-level `object`

### File size discipline

- Maximum 400 lines per file
- Maximum 50 lines per function
- If a file exceeds 400 lines, extract a module or class — do not extend the file

---

## Android Constraints

The following are non-negotiable Android platform realities. Work within them, never around them.

1. **Foreground service requirement (Android 8+):** Engine must call `startForeground()` within 5 seconds of `onStartCommand()`. Missing this causes ANR.
2. **Background service restrictions (Android 12+):** Cannot start a foreground service from the background without `FOREGROUND_SERVICE_SPECIAL_USE` or equivalent permission. Engine must be started from a user-visible context (Activity or existing foreground service).
3. **Doze mode:** Android may stop network and CPU in Doze. Model loading from disk must complete before Doze activates, or the engine must hold a `WakeLock` during critical operations.
4. **Memory limits:** Android may kill background processes. Engine runs at foreground service priority (`oom_adj = -1`). Client apps must handle `DeadObjectException` on IPC calls.
5. **IPC transaction size limit:** Binder transactions are limited to ~1MB. Do not pass large inference results through AIDL directly — use shared memory (`MemoryFile` / `SharedMemory`) for large payloads.
6. **Permission declaration:** All custom IPC permissions must be declared in the engine app's `AndroidManifest.xml` with `protectionLevel="signature"` or `"signatureOrSystem"`. Do not use `"normal"` for engine binding permissions.
7. **Battery optimization:** Engine must handle being added to battery optimization exemption list. Document the requirement for end users clearly.

---

## Module Boundaries

| Module | What it owns | What it must not import |
|---|---|---|
| `engine-api` | AIDL interfaces, data classes, client SDK | `engine-core`, `engine-native`, `model-manager`, `security`, `telemetry` |
| `engine-core` | Inference orchestration, request queue, session manager | `app` |
| `engine-native` | JNI bridge to llama.cpp, native model loading | `app`, `engine-api` (only engine-core calls engine-native) |
| `model-manager` | Model download, hash validation, local storage management | `engine-core`, `engine-native` |
| `security` | Caller validation, permission checks, signature verification | `engine-core`, `engine-native`, `model-manager` |
| `telemetry` | Structured local logging, metrics collection | No other module (telemetry is a sink, not a source) |
| `app` | UI (status, model download), foreground service host | Only via declared interfaces — no direct calls to engine-core internals |

**Import rule:** If module A needs something from module B outside its allowed boundary, the solution is to define an interface in `engine-api` and have B implement it. Do not add a direct dependency.

---

## Security Rules

1. **Validate every IPC caller.** In `onBind()` and in every AIDL method, check the calling app's UID against the allowlist. Reject unauthorized callers with `SecurityException` or a typed error — do not serve them.
2. **No dynamic permission grants.** Permissions are declared statically in the manifest. Do not grant or revoke permissions at runtime.
3. **Signature-level binding only.** The binding permission (`r2h.permission.BIND_ENGINE`) must use `protectionLevel="signature"`. Only apps signed with the same certificate may bind without explicit user approval. (Assumption: initial deployment is within a controlled certificate context.)
4. **Model file integrity.** Every model file must be validated against a SHA-256 hash before loading. Reject files that do not match. Log the rejection in telemetry.
5. **No logging of inference content.** Telemetry must never log prompt text, response text, or any user-generated content. Log metadata only (token count, latency, error codes).
6. **No external URLs in engine-core or engine-native.** All network calls are restricted to model-manager. Engine-core and engine-native must compile with no network permissions.

---

## Performance Rules

1. **Model load time target:** < 8 seconds on a mid-range device (Snapdragon 778G class) for a Q4_K_M quantized 3B parameter model.
2. **Inference latency target:** First token in < 2 seconds, subsequent tokens at > 5 tokens/second on the same hardware class.
3. **IPC round-trip overhead:** < 5ms per call excluding inference time.
4. **Memory ceiling:** Engine process must not exceed 2.5GB RSS. If model + runtime would exceed this, refuse to load and return a typed error.
5. **Request queue:** Maximum 10 concurrent requests queued. Requests beyond the limit are rejected with `QUEUE_FULL` error code — not silently dropped.
6. **Cold start:** Engine service must be ready to accept IPC calls within 15 seconds of process start (including model load).
7. **Idle behavior:** If no requests received in 10 minutes and no clients are bound, the engine may unload the model from memory (not process) to reduce RSS. Reload on next request.

---

## AI Engine Integration Rules

These rules govern the boundary between the Kotlin layer and the native inference runtime.

1. **All JNI calls go through `engine-native` only.** No other module calls JNI directly.
2. **The inference executor is single-threaded per model instance.** Do not call the llama.cpp inference function concurrently from multiple threads on the same context. Queue management in `engine-core` is responsible for serialization.
3. **Prompt construction is the responsibility of `engine-core`.** The native layer receives a fully constructed prompt string. It does not apply templates, system prompts, or formatting.
4. **Token callbacks from native must be dispatched on a background thread.** Never deliver token callbacks on the main thread.
5. **Model context is owned by `engine-native`.** No other module holds a reference to the native model context pointer. All access is through the JNI interface.
6. **Inference cancellation must be supported.** The JNI interface must expose a cancel method. `engine-core` must call it when a client disconnects mid-inference.

---

## What the Agent Must Never Do

- **Never add a new module dependency without explicit justification in the PR/commit message.**
- **Never modify `engine-api` AIDL files without incrementing the interface version and documenting the change.**
- **Never add `ACCESS_NETWORK_STATE`, `INTERNET`, or any network permission to `engine-core` or `engine-native` modules.**
- **Never use `Thread.sleep()` in production code.**
- **Never use `System.exit()` or `Process.killProcess()` in any module.**
- **Never catch `Exception` or `Throwable` at a broad scope without re-throwing or converting to a typed error.**
- **Never log user content (prompts, responses) to Logcat or any log sink.**
- **Never add UI code to `engine-core`, `engine-native`, `model-manager`, `security`, or `telemetry`.**
- **Never write to shared external storage — use app-specific internal storage only.**
- **Never hardcode model file paths — always resolve through `model-manager`.**
- **Never add a placeholder implementation and mark it as complete — stubs must be clearly annotated with `TODO` and a tracking reference.**

---

## Definition of Done for Generated Code

A piece of code is done when ALL of the following are true:

- [ ] Compiles with zero errors and zero warnings in strict mode
- [ ] All public functions have explicit return types
- [ ] All error paths return typed results — no unchecked exceptions thrown across module boundaries
- [ ] Unit tests exist for all non-trivial logic (pure functions, use cases, repositories)
- [ ] No TODOs left unless the TODO has a ticket reference and justification
- [ ] Module boundary rules are respected (no illegal imports)
- [ ] Security rules are respected (no unauthenticated IPC paths left open)
- [ ] Performance rules are documented in code comments for any function on a hot path
- [ ] No hardcoded strings, paths, or values that belong in constants or config
- [ ] No debug logging left active on production code paths
- [ ] ProGuard/R8 rules updated if new public API is added to `engine-api`

---

## File Edit Discipline

- Read the full file before making any edit
- Make the smallest edit that achieves the goal — do not restructure files unnecessarily
- Do not reformat code that is not being changed — formatting-only diffs pollute blame history
- If a file exceeds 400 lines after an edit, flag it and propose an extraction plan before continuing
- Do not add boilerplate comments (author, date, copyright headers) unless the project explicitly requires them
- Do not add `@SuppressWarnings` without a comment explaining why the warning is genuinely irrelevant

---

## Dependency Discipline

- No new external dependencies without explicit justification
- Prefer AndroidX and Jetpack libraries for Android concerns
- Prefer stdlib/coroutines for concurrency — do not add RxJava
- Do not add reflection-heavy libraries (Gson preferred over Moshi only if Moshi causes issues; KotlinX Serialization is preferred)
- Every dependency must have a pinned version — no `+` version ranges
- Every native library (.so, .a) must have a documented provenance and build instructions
- The llama.cpp library version must be tracked and updated intentionally — never auto-updated

---

## Output Style Requirements

- Code comments explain *why*, not *what*
- Function names are verbs: `loadModel()`, `submitRequest()`, `validateCaller()`
- Do not leave commented-out code blocks — delete them
- All TODO comments must follow format: `// TODO(#<issue-number>): <description>`
- Commit messages follow: `<type>: <description>` (feat, fix, refactor, chore, perf, docs, test)
- No commit message should be `"fix"`, `"update"`, or `"changes"` — describe what changed and why
