# SPRINT_DELIVERY_PLAN.md

---

## Sprint Planning Assumptions

- Sprint length: 2 weeks
- Team size: 1–2 engineers (see ENGINEERING_TASK_BREAKDOWN.md ownership split)
- Sprints are time-boxed; if a story is not complete by sprint end, it carries over — scope is not compressed to meet the sprint boundary
- Each sprint has one primary goal. If the goal is not achieved, the sprint is not complete, even if other work was done
- "Demo target" means: a real device, running real code, demonstrating the stated behavior in front of a person — not a slide, not a screenshot of code
- "Usable" means: the stated capability works end-to-end and meets its MODULE_ACCEPTANCE_CRITERIA.md criteria — not "mostly works" or "works on the happy path"
- Sprint 1 begins after Phase 0 (repo scaffold) is complete — Phase 0 is a prerequisite, not a sprint
- Velocity estimates are based on ENGINEERING_TASK_BREAKDOWN.md hour estimates assuming ~60 productive engineering hours per sprint per engineer

---

## Pre-Sprint: Phase 0 Completion (not a sprint)

**Scope:** E1 entirely (all 13 tasks)

**Completion criteria:**
- Both `r2h-ai-engine` and `r2h-magician` build cleanly
- All modules exist with correct dependency graph
- `detekt`, `lint`, and module-guard rules are enforced
- Empty test suites pass on CI
- Git tags: `v0.0.1-scaffold` on both repos

**Estimated effort:** 1–2 days per engineer
**Gate:** Do not start Sprint 1 until this is done

---

## Sprint 1

**Goal:** The engine runs as a foreground service that Android does not kill. A human can observe the service running after closing the app.

**Epics in scope:** E2 (Engine Service Lifecycle)

**Stories:**
- E2-S1: EngineService implementation (all 7 tasks)
- E2-S2: MainActivity (all 3 tasks)
- E2-S3: Acceptance verification (all 4 tasks)

**Stories explicitly excluded:**
- Anything from E3 or later
- BOOT_COMPLETED receiver
- Model loading (not yet)

**Hour estimate:** ~32h of implementation + ~12h of testing = ~44h total

**Demo target (end of Sprint 1):**
> Start the engine app on a physical device. Close the app. Put the device face-down on a table. Wait 10 minutes. Pick it up. Show `adb shell dumpsys activity services` with `EngineService` still listed. Show the notification in the status bar.

**What is usable at the end of Sprint 1:**
- A persistent foreground service that survives device idle
- A minimal status screen in the engine app
- Unit and instrumented tests for service lifecycle

**What must be deferred:**
- Model loading (Phase 3 dependency)
- IPC binding (Phase 2 dependency)
- Any client app work

**Delivery risks for Sprint 1:**

| Risk | Likelihood | Mitigation |
|---|---|---|
| `foregroundServiceType` declaration rejected by Play Store policy | Medium | Research exact policy before declaring type; use `dataSync` initially; flag for review |
| `POST_NOTIFICATIONS` permission not granted by test user | Low | Add runtime permission request in `MainActivity` |
| Service killed unexpectedly on specific OEM devices | Medium | Test on Samsung and Pixel (OEM Doze behavior differs); document known limitations |

**Sprint 1 exit criteria:**
- APP-01 through APP-08 all pass (from MODULE_ACCEPTANCE_CRITERIA.md)

---

## Sprint 2

**Goal:** An authorized client app can bind to the engine over AIDL, call `getStatus()`, and receive a typed response. An unauthorized app cannot bind.

**Epics in scope:** E3 (IPC Contract), E4 (Client Binding and Security)

**Stories:**
- E3-S1: AIDL interface definition (7 tasks)
- E3-S2: engine-api AAR publishing (3 tasks)
- E4-S1: CallerValidator first implementation (3 tasks)
- E4-S2: EngineServiceImpl binding (9 tasks)
- E4-S3: EngineClient (8 tasks)

**Hour estimate:** ~70h. This is the heaviest sprint. If team is 1 engineer, plan for sprint overrun into Sprint 3 start.

**Stories explicitly excluded:**
- Anything involving real inference (E5, E6)
- Model download or management (E9)
- UI beyond what was completed in Sprint 1

**Demo target (end of Sprint 2):**
> Install engine app and Magician app on a device. Magician starts, calls `EngineClient.connect()`, shows "Connected" status. Display `EngineStatus{modelLoaded: false}`. Install a test APK without the correct signing cert; show that it cannot bind (returns null, no crash).

**What is usable at the end of Sprint 2:**
- AIDL interface v1 locked and documented
- `engine-api` AAR importable by any client project
- Secure binding: only authorized clients connect
- `EngineClient` in Magician handles connect, disconnect, and engine death

**What must be deferred:**
- Real inference (blocked on Sprint 3)
- Streaming and queue (blocked on Sprint 3)
- Security hardening with persistent allowlist (Sprint 5)

**Delivery risks for Sprint 2:**

| Risk | Likelihood | Mitigation |
|---|---|---|
| AIDL definition requires revision after client integration | High | Review AIDL interface with both engine and client perspective before finalizing; treat first draft as subject to one round of revision |
| `engine-api` AAR publication configuration is complex with local Maven | Medium | Use a simple file-based dependency first; migrate to local Maven in a follow-up task |
| Signing certificate setup for signature-level permission | Medium | Document exact signing setup; test with two explicitly-keyed debug certs |

**Sprint 2 exit criteria:**
- API-01 through API-07 pass
- SEC-01 through SEC-03 pass (binding security only; full security module in Sprint 5)
- EC-01 through EC-07 pass

---

## Sprint 3

**Goal:** A client submits a text prompt. The engine runs real inference using a loaded GGUF model. The client receives the complete response. Latency is measured and documented.

**Epics in scope:** E5 (Native Inference Runtime), E6 (Basic Inference Path)

**Stories:**
- E5-S1: llama.cpp integration (3 tasks)
- E5-S2: JNI model load/unload (4 tasks)
- E5-S3: JNI inference (5 tasks)
- E6-S1: model-manager basic loading (4 tasks)
- E6-S2: engine-core orchestration (5 tasks)
- E6-S3: End-to-end acceptance (3 tasks)

**Hour estimate:** ~80h. This is the highest-risk sprint due to native code and hardware dependency.

**If two engineers:**
- Engineer A: E5-S1, E5-S2, E5-S3 (native layer)
- Engineer B: E6-S1, E6-S2, and begin E12-S1 (UI components, no engine dependency)

**Stories explicitly excluded:**
- Streaming (Sprint 4)
- Request queue (Sprint 4)
- Model download (Sprint 5)

**Demo target (end of Sprint 3):**
> On a physical device, open Magician's chat screen. Type "What is 2+2?" Tap send. The engine processes the request. A response appears in the chat. The response took less than 10 seconds total. Show the latency measurement on screen.

**What is usable at the end of Sprint 3:**
- End-to-end inference works (non-streaming, no queue, single client)
- Performance baseline documented
- `NativeInferenceEngine` fully implemented with load, infer, unload

**What must be deferred:**
- Streaming token-by-token delivery (Sprint 4)
- Queue and concurrent client handling (Sprint 4)
- Session context (Sprint 4)

**Delivery risks for Sprint 3:**

| Risk | Likelihood | Mitigation |
|---|---|---|
| llama.cpp CMake build fails with NDK version | High | Pin NDK version in `local.properties`; test build on CI before writing inference code |
| Inference too slow on test device (< 1 tok/s) | Medium | Switch to smaller model (1B parameters); document hardware minimum requirement explicitly |
| JNI streaming callback deadlocks JVM | Low (not implemented in Sprint 3) | Not in scope; defer to Sprint 4 |
| GGUF model file not available on test device | Medium | Write `setup-test-model.sh` script in E6-S1-T4; execute before testing |

**Sprint 3 exit criteria:**
- NATIVE-01 through NATIVE-11 pass
- CORE-01 (queue — basic), CORE-06, CORE-07 pass
- CROSS-02 passes (end-to-end inference)
- NF-01 (load time), NF-02 (first token), NF-03 (tok/s) documented

---

## Sprint 4

**Goal:** Inference is streamed token by token. Inference can be cancelled. Multiple concurrent requests are queued. A session context is maintained across turns.

**Epics in scope:** E7 (Streaming and Queue), E8 (Session Control), continued E12

**Stories:**
- E7-S1: Streaming JNI (4 tasks)
- E7-S2: Cancellation (4 tasks)
- E7-S3: Request queue (7 tasks)
- E8-S1: SessionManager (6 tasks)
- E12-S2: ChatViewModel (6 tasks) — can overlap with E7 if two engineers
- E12-S3: Chat screen (3 tasks)

**Hour estimate:** ~85h

**Demo target (end of Sprint 4):**
> Open Magician chat on device. Type a prompt. Watch tokens appear one by one as the engine generates them. Tap the cancel button mid-response; generation stops. Send a second message in the same session; the response takes the previous exchange into account.

**What is usable at the end of Sprint 4:**
- Streaming token delivery works
- Cancellation works
- Request queue enforces limit and ordering
- Session context maintained across multi-turn conversations
- Magician chat screen is functionally complete (minus voice)

**What must be deferred:**
- Model download and management (Sprint 5)
- Security hardening (Sprint 5)
- Telemetry (Sprint 6)

**Delivery risks for Sprint 4:**

| Risk | Likelihood | Mitigation |
|---|---|---|
| JNI token callback with `AttachCurrentThread` causes JVM instability | Medium | Test callback pattern in isolation before wiring into full inference; use documented JNI thread attachment pattern |
| Queue drain coroutine has race condition under concurrent test | Medium | Use `TestCoroutineDispatcher`; test with explicit concurrency harness |
| Streaming IPC exceeds Binder 1MB limit for long responses | Low | Each token is small (< 50 bytes); verify single transaction size; streaming avoids accumulation in one call |

**Sprint 4 exit criteria:**
- NATIVE-05, NATIVE-06 pass (streaming, cancellation)
- CORE-01 through CORE-08 all pass
- CHAT-01 through CHAT-07 pass

---

## Sprint 5

**Goal:** Users can download a model. The engine validates it. Users can switch between installed models without restarting. Security is production-grade with persistent allowlist and signature verification.

**Epics in scope:** E9 (Model Management), E10 (Security Hardening)

**Stories:**
- E9-S1: ModelDownloader (4 tasks)
- E9-S2: ModelValidator (4 tasks)
- E9-S3: ModelManifest and ModelSwitcher (5 tasks)
- E9-S4: Model management UI (3 tasks)
- E10-S1: Persistent allowlist (4 tasks)
- E10-S2: Signature verification (3 tasks)
- E10-S3: Rate limiting (3 tasks)
- E10-S4: Security management UI (2 tasks)
- E10-S5: CI security gate (3 tasks)

**Hour estimate:** ~90h. This is a large sprint; carry-over from Sprint 4 may compress this.

**Demo target (end of Sprint 5):**
> In the engine app: download a GGUF model from a URL (show progress bar); wait for validation; activate it. Switch back to the first model without restarting the app. In the security screen: add a trusted client; revoke it; show it no longer appears in the list. Show the OWASP check passing in CI.

**What is usable at the end of Sprint 5:**
- Model download, validation, and hot-swap work end-to-end
- Security model is production-ready: persistent allowlist, signature verification, rate limiting
- Security sign-off document produced

**What must be deferred:**
- Telemetry (Sprint 6)
- Soak testing (Sprint 6)
- Voice feature (post Sprint 6)

**Delivery risks for Sprint 5:**

| Risk | Likelihood | Mitigation |
|---|---|---|
| Android `DownloadManager` behaves differently across OEM versions | Medium | Test on Samsung and Pixel; use `ContentResolver` to track download state |
| Model hot-swap timing: race between in-flight inference and unload | High | Implement explicit wait-for-completion gate before unload; test with concurrent inference during swap |
| OWASP check flags a dependency used by llama.cpp build | Medium | Isolate native build dependencies from Java/Kotlin dependencies in OWASP scan config |
| `EncryptedSharedPreferences` initialization fails on older devices | Low | Test on API 29; use fallback if `MasterKey` creation fails |

**Sprint 5 exit criteria:**
- MM-01 through MM-08 pass
- SEC-01 through SEC-09 pass
- Security sign-off document committed to `docs/security/sprint5-sign-off.md`

---

## Sprint 6

**Goal:** The engine emits structured telemetry locally. The system is stable under sustained load. All release-blocking criteria are met. A release candidate is ready.

**Epics in scope:** E11 (Telemetry), E13 (Stability and Soak Testing)

**Stories:**
- E11-S1: TelemetryWriter (5 tasks)
- E11-S2: TelemetryReader and wiring (6 tasks)
- E13-S1: Stability verification (5 tasks)
- Release gate execution: collect all MODULE_ACCEPTANCE_CRITERIA.md sign-offs

**Hour estimate:** ~75h, including soak test time (1h passive wait)

**Demo target (end of Sprint 6):**
> Run the full inference pipeline for 10 minutes. Open the engine app stats screen: show inference count, average latency, error rate — all drawn from local telemetry. Kill the engine 5 times in succession; show it restarts and resumes each time. Show the soak test memory profile: flat line over 60 minutes.

**What is usable at the end of Sprint 6:**
- Telemetry logs all operational events locally
- Engine is stable under sustained load (1h soak test passed)
- All MODULE_ACCEPTANCE_CRITERIA.md criteria verified
- Release candidate ready for human approval

**What must be deferred:**
- Voice feature (Phase 8 — separate sprint)
- Multi-model per-client assignment (post-v1)
- OEM integration (post-v1)

**Delivery risks for Sprint 6:**

| Risk | Likelihood | Mitigation |
|---|---|---|
| Soak test reveals memory leak that requires native investigation | Medium | Reserve 2 days for soak test result analysis; do not close sprint until leak is resolved or documented |
| Telemetry file rotation logic has edge case at midnight | Low | Test with mocked clock; include day-boundary test |
| Release gate reveals previously undiscovered cross-module issue | Medium | Run release gate checklist at end of Sprint 5; address findings in Sprint 6 rather than waiting until end |

**Sprint 6 exit criteria:**
- TEL-01 through TEL-08 pass
- CROSS-01 through CROSS-06 pass
- NF-01 through NF-07 documented and at or above pass threshold
- All release-blocking criteria (marked `[RELEASE BLOCKER]`) pass
- A8 Release Readiness Agent checklist complete
- Human approval received

---

## Dependencies per Sprint

| Sprint | Depends on |
|---|---|
| Sprint 1 | Phase 0 complete |
| Sprint 2 | Sprint 1 complete (service running) |
| Sprint 3 | Sprint 2 complete (AIDL defined, binding working) |
| Sprint 4 | Sprint 3 complete (blocking inference working) |
| Sprint 5 | Sprint 4 complete (queue and session working) |
| Sprint 6 | Sprint 5 complete (security and model management working) |

No sprint may begin before its predecessor's exit criteria are met.

---

## What Must Be Deferred

The following items are explicitly out of scope for all 6 sprints:

| Item | Reason | Earliest re-evaluation |
|---|---|---|
| Voice input/output (feature-voice) | Depends on stable engine (all 6 sprints) | Post-v1, Phase 8 sprint |
| BOOT_COMPLETED auto-start | Battery and Play Store policy risk | Post-v1, explicitly justified |
| Cloud fallback inference | Contradicts product thesis | Never (unless product direction changes) |
| Multi-model simultaneous contexts | Memory and complexity risk | Post-v2 |
| Cross-app shared context | Security complexity too high for v1 | Post-v2 |
| Fine-tuning / LoRA | Out of product scope | Not planned |
| OEM system app integration | Requires external partnerships | Not planned |
| Public model catalog / marketplace | Requires backend infrastructure | Not planned |

---

## Delivery Risks by Sprint (Summary)

| Sprint | Highest risk | Contingency |
|---|---|---|
| S1 | OEM foreground service behavior | Test on Samsung early; document limitations |
| S2 | AIDL revision after client integration | Budget one revision round in sprint estimate |
| S3 | llama.cpp build failure or performance shortfall | Pin NDK; have fallback model size; document minimum hardware |
| S4 | JNI token callback JVM instability | Isolate and test callback pattern before full integration |
| S5 | Model hot-swap race condition | Explicit wait gate; dedicated instrumented test |
| S6 | Soak test memory leak requiring native investigation | Reserve time; do not rush to close; document if unresolved with tracking reference |

---

## Final Delivery Assessment

At the end of Sprint 6, if all exit criteria are met, the system delivers:

**r2h-ai-engine v1.0:**
- Foreground service, production-stable
- AIDL v1 interface, documented and locked
- End-to-end text inference with streaming
- Bounded request queue, cancellation, session context
- Model download, validation, and hot-swap
- Production-grade security: signature verification, persistent allowlist, rate limiting
- Local structured telemetry
- 1-hour soak test passed
- All MODULE_ACCEPTANCE_CRITERIA.md criteria verified

**r2h-magician v1.0:**
- Connects to engine via `EngineClient`
- Streaming chat interface
- Handles all engine error states gracefully
- Session-aware multi-turn conversation

**Not delivered in v1.0:**
- Voice input/output
- Model marketplace
- Cross-app context sharing
- OEM integration
- Cloud fallback

This is a correct and intentional scope for v1.0. The missing features are not failures — they are deferred work with defined prerequisites.
