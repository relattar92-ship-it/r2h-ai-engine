# APP_STATE_FEATURE_WORKFLOW_AND_MARKET_ASSESSMENT.md

---

## Product Summary

**Project:** R2H AI Engine
**Type:** Local AI infrastructure layer for Android, structured as a standalone engine app serving one or more client applications.
**Model:** One AI engine app (the "brain") communicates with client apps (the "bodies") over a secure inter-process communication (IPC) channel. The engine hosts the model, inference runtime, and request dispatcher. Client apps consume AI capabilities without bundling the model themselves.
**Maturity:** Pre-alpha. Module directories created, no implementation exists yet.
**Deployment target:** Android 10+ devices (assumption: minimum SDK 29).
**Distribution strategy:** Not yet defined. Engine app could be published on Play Store independently, or sideloaded as a system-level companion.

---

## Problem Being Solved

### Primary Problem
Android app developers have no ergonomic, privacy-respecting, on-device AI inference layer that can be shared across multiple apps without each app bundling its own model, its own inference runtime, or calling a cloud API.

### Secondary Problems
1. Model duplication: every app embedding a local model bloats APK/AAB size by 500MB–4GB per app.
2. Inference cold-start per app: each app must independently load and warm up the model.
3. Cloud dependency: most AI-powered Android apps depend on external APIs, which introduces latency, cost, and privacy exposure.
4. No shared context: without a shared engine, each app's AI session is isolated — no cross-app memory or continuity.
5. No standard IPC interface for AI: no agreed binding interface exists for Android apps to request AI inference locally.

---

## Target Users

### Primary: Android app developers (B2B / B2D)
- Building AI-powered features into their Android apps
- Want to ship on-device AI without managing model infrastructure
- Audience size: tens of thousands of active Android developers building AI features

### Secondary: End users of client apps
- Users of any app that integrates with this engine
- Expect fast, private, offline AI responses
- Will not know or care that the engine exists as a separate app

### Tertiary: Enterprise Android OEM integrators (long-term)
- Want a managed on-device AI stack for custom Android builds
- Willing to pre-install engine as a system app

---

## Core Value Proposition

> One model. One runtime. Multiple apps. Zero cloud.

- **Privacy by default:** all inference runs locally, no data leaves the device
- **No duplication:** single model instance shared across all registered client apps
- **Lower memory footprint per app:** clients do not hold the model; only the engine does
- **Faster cold start after first load:** model stays warm in the engine process
- **Offline first:** no network required after initial model download
- **Neutral inference layer:** engine is app-agnostic; any client app can bind to it

---

## Current Product State Assessment

| Dimension | Status | Notes |
|---|---|---|
| Module structure | Scaffolded only | Directories created: app, engine-api, engine-core, engine-native, model-manager, security, telemetry |
| Implementation | None | All modules empty |
| Build system | Unknown | No `build.gradle` files detected |
| IPC layer | Not implemented | Design not finalized |
| Model runtime | Not implemented | GGUF / llama.cpp or ONNX path not chosen |
| Client SDK | Not implemented | `engine-api` module scaffolded only |
| Security layer | Not implemented | `security` module scaffolded only |
| Model management | Not implemented | `model-manager` module scaffolded only |
| Tests | None | No test directories detected |
| CI/CD | None | Not configured |

**Verdict:** Day-zero project. No working code exists. The documentation and planning phase must produce a buildable foundation before any feature claims are valid.

---

## Feature Inventory

### Tier 1 — Foundation (must ship before anything else works)

| Feature | Description |
|---|---|
| Engine app process | Android service that stays alive, hosts the model |
| AIDL/Messenger IPC binding | Contract for client apps to connect and submit requests |
| Model loader | Load GGUF or ONNX model from local storage into memory |
| Inference executor | Run prompt through model, return token stream or final text |
| Client SDK (engine-api) | Android library clients import to call the engine |
| Process lifecycle management | Foreground service with persistent notification, survives Doze |
| Permission and registration check | Only allowlisted apps can bind to the engine |

### Tier 2 — Operational (required for production viability)

| Feature | Description |
|---|---|
| Model manager | Download, validate (hash check), store, and switch models |
| Request queue | Queue concurrent inference requests from multiple clients |
| Session context | Maintain per-client conversation context across calls |
| Telemetry sink | Internal logging of inference latency, token counts, errors |
| Engine health API | Clients can query: is engine alive? Is model loaded? |
| Graceful degradation | Return an error with code when engine cannot serve, not silent failure |

### Tier 3 — Differentiation (build after Tier 1 and 2 are stable)

| Feature | Description |
|---|---|
| Multi-model support | Switch between models per request or per client binding |
| Streaming token output | Token-by-token streaming over IPC to client |
| Prompt template registry | Registered prompt templates per use-case or client app |
| Cross-app context sharing | Opt-in shared memory/context across client sessions |
| On-device fine-tuning hooks | Structured LoRA adapter loading (long-term) |
| OEM integration mode | Headless engine mode for system-level integration |

### Tier 4 — Deferred / Kill

| Feature | Decision |
|---|---|
| Cloud fallback inference | **Defer.** Breaks the core privacy guarantee. Only add if enterprise demand proves it. |
| Built-in UI in engine app | **Minimal.** Engine app UI is a settings/status panel only. Not a product surface. |
| Custom model training | **Kill for now.** Out of scope for v1 and v2. |
| Multimodal (vision/audio) | **Defer.** Add only after text inference pipeline is stable and proven. |

---

## User Workflow Map

### Workflow 1: Developer Integrates Engine SDK into Their App

```
Developer adds engine-api dependency (AAR or Maven)
  → Declares ENGINE_BIND permission in AndroidManifest
  → Implements EngineClient in their app
  → On app start: EngineClient.connect()
  → Engine service binds, returns IBinder
  → Developer calls: engine.infer(prompt, config, callback)
  → Engine queues request
  → Engine runs inference
  → Engine returns result via callback
  → Developer renders result in UI
```

### Workflow 2: End User First Launch (Engine App)

```
User installs engine app
  → Opens engine app
  → Sees status screen: "No model loaded"
  → Taps "Download Model"
  → Model manager downloads GGUF file (progress shown)
  → Hash validation runs automatically
  → Status updates to "Model ready"
  → Foreground service starts
  → Engine ready to serve bound clients
```

### Workflow 3: Client App Request Lifecycle (Runtime)

```
Client app calls engine.infer(prompt, params)
  → IPC call received by EngineService
  → Request placed in queue with client ID and priority
  → Inference executor picks request from queue
  → llama.cpp / ONNX runtime runs generation
  → Tokens generated
  → Result returned via IPC callback
  → Client receives result string (or stream)
  → Client app renders output
```

### Workflow 4: Engine Recovery After Process Kill

```
Android kills engine process (memory pressure)
  → Client app IPC call fails with DEAD_OBJECT
  → Client SDK detects disconnection
  → Client SDK triggers reconnect with backoff
  → Engine service restarts via START_STICKY
  → Model reloads from disk
  → Client SDK rebinds successfully
  → Pending request retried or error returned to caller
```

### Workflow 5: Model Update

```
Model manager detects new model version (manual trigger or background check)
  → User notified in engine app
  → User taps "Update"
  → New model downloads alongside current
  → Hash validated
  → Active inference requests complete
  → Engine swaps to new model
  → Old model deleted
  → Clients continue without interruption (with brief reconnect)
```

---

## Feature Priority Matrix

| Feature | Impact | Effort | Priority |
|---|---|---|---|
| Engine Android service | Critical | High | P0 |
| AIDL IPC binding contract | Critical | Medium | P0 |
| Model loader (GGUF via llama.cpp) | Critical | High | P0 |
| engine-api client SDK | Critical | Medium | P0 |
| Inference executor | Critical | High | P0 |
| Request queue | High | Medium | P1 |
| Process lifecycle (foreground service) | High | Medium | P1 |
| Permission/registration check | High | Low | P1 |
| Model manager (download + validate) | High | Medium | P1 |
| Session context | Medium | Medium | P2 |
| Telemetry | Medium | Low | P2 |
| Health API | Medium | Low | P2 |
| Streaming token output | Medium | High | P2 |
| Multi-model support | Low | High | P3 |
| Cross-app context sharing | Low | High | P3 |
| OEM integration mode | Low | Very High | P4 |

---

## Market Comparison

| Competitor / Alternative | What they do | Gap this project fills |
|---|---|---|
| Google ML Kit | On-device ML, but task-specific (vision, NLP basics), no LLM inference | LLM-class reasoning, not just classification |
| MediaPipe LLM Inference API | Google's newest on-device LLM API. Single-app only, no shared engine across apps | Shared engine across apps, device-wide |
| ONNX Runtime Mobile | Generic runtime, no Android service layer, no client SDK, no model management | Full service + SDK abstraction |
| llama.cpp (raw) | Core inference, but no Android service layer, no IPC, no multi-app | Production service layer around llama.cpp |
| MLC LLM Android | Strong runtime, some Android support, but app-embedded model | Shared engine model, not per-app embed |
| Samsung / Qualcomm on-device AI | OEM-locked, not accessible to third-party developers | Open, developer-accessible |
| Ollama (conceptually) | Ollama does exactly this — but on desktop, not Android | Ollama for Android, essentially |

**Most direct analogy:** Ollama on Android, with a native IPC interface for Android apps.

---

## Competitive Edge

1. **Shared model across apps** — no other public solution offers this cleanly on Android
2. **Android-native IPC** — uses Android's own service binding model, not a localhost HTTP server (which is fragile in background on Android)
3. **Privacy-first architecture** — data never leaves device, no API keys required
4. **Developer SDK abstraction** — developers do not need to understand llama.cpp or model formats
5. **Model manager built-in** — no separate tooling required to manage model versions

---

## Key Risks

### Technical Risks

| Risk | Severity | Mitigation |
|---|---|---|
| Android kills engine process under memory pressure | High | Foreground service + proper lifecycle; client SDK auto-reconnect |
| IPC throughput insufficient for token streaming | High | Benchmark early; consider Shared Memory (AIDL + ashmem) for streaming |
| Model load time too slow for user patience | Medium | Load on service start, keep warm; show status to user |
| GGUF inference speed insufficient on mid-range hardware | High | Use Q4_K_M quantization; set minimum hardware spec explicitly |
| AIDL versioning breaks client compatibility | Medium | Version AIDL interface from day one; never break existing methods |
| Android 12+ background service restrictions | High | Comply with foreground service requirements; handle WorkManager fallback |

### Product Risks

| Risk | Severity | Mitigation |
|---|---|---|
| Developers won't install a companion app for AI | High | Make SDK graceful when engine is absent; clear install prompts |
| Play Store may restrict sideloaded engine binding | Medium | Research Play policy; consider Play-distributed engine app |
| Model file size creates bad UX (multi-GB download) | Medium | Default to smallest viable model; offer model size tiers |
| No client apps = no engine value | High | Build at least one real client app alongside engine |

---

## Recommendation: Build / Adjust / Narrow / Kill

**Recommendation: BUILD — with narrow scope enforcement**

Reasons:
- The core infrastructure gap is real and unaddressed on Android
- The architecture is technically sound and achievable
- The analogy to Ollama validates the demand pattern
- Risk profile is manageable if scope is disciplined

**Conditions:**
1. Do not build Tier 3 features until Tier 1 is fully working and tested
2. Build a real client app in parallel — engine without a client is not demonstrable
3. Set a concrete minimum hardware spec and test on it (not just a flagship)
4. Define and document the AIDL interface before writing any implementation
5. Do not add cloud fallback to v1 — it contradicts the product thesis

---

## Final Strategic Verdict

This is a **platform play**, not a feature play. The engine is not the product — the ecosystem of client apps is. If no client apps adopt the engine, the engine has no value. Therefore:

- The engine must be invisible, reliable, and fast
- The SDK must be trivially easy to integrate (< 30 min from zero to first inference call)
- The first client app must be built by the same team to prove the loop works
- Documentation and developer experience are first-class engineering concerns, not afterthoughts
- Scope must be defended aggressively — this project will fail if it tries to be too many things before the foundation is proven
