# SnoreTrace — Development roadmap

**Project:** Offline, open-source Android snoring journal  
**Development agent:** Codex, using the user's selected OpenAI 6.3 Astra model  
**Initial physical test target:** Samsung device, Android 17 / One UI 9.0 (user-provided)  
**Design:** Modern, minimalist wellness aesthetic; no medical claims  
**Status:** M3–M6 passed local and hosted checks. Josh authorized progression on emulator passes. [Hardware checks](docs/SAMSUNG_RC.md) are assumed for progression only and remain unverified. See [evidence](docs/TEST_RESULTS.md).

## 1. Goal and boundaries

SnoreTrace should answer three questions: Did I snore, when/how much did I snore, and how do my patterns compare across nights and lifestyle factors?

The MVP starts recording immediately on explicit user action; continues with the screen off; stops manually or at a configurable maximum duration; preserves partial sessions if interrupted; detects snoring locally; saves only suspected-snoring clips; supports playback and reversible false-positive corrections; and displays nightly and historical statistics. It must work offline without accounts, telemetry, cloud dependencies, or audio export.

Supported metrics: detected snoring duration, percentage of valid recording time, relative light/moderate/loud intensity, episode count, longest episode. Support selecting two nights for comparison and filtering trends by lifestyle factors, without automated interpretation or causal claims. Lifestyle factors: alcohol, sleeping position, exercise, nasal strips, user-defined factors, and notes. All factors support configurable defaults; values are snapshotted per session. Custom types: yes/no, single choice, number, text. No congestion or sleeping-environment presets.

Audio and statistical metadata have independent retention policies, configured in onboarding and editable later. Store audio privately and warn at each additional 512 MiB threshold (512 × 1024² bytes), not a hard cap. Export statistical data as CSV/JSON only; local backup/restore of non-audio records and settings. No audio in export, backup, logs, telemetry, or source control. No partner identification. No scheduled/delayed start, sensitivity controls, clinical diagnoses, sleep stages, wearable integrations, automated pattern interpretation, custom model training, iOS, or paid services in the MVP.

Default proposals (change if a justified decision is recorded): maximum capture 12 hours, audio retention 7 days, statistics retention 365 days, theme follows system. Keep at least one explicit retention choice in onboarding; offer no-limit statistics retention. Use a fixed, versioned classifier configuration. Verify model/dependency licenses before redistribution.

## 2. Working approach

- Use native Kotlin, Jetpack Compose/Material 3, Room, DataStore, Android AudioRecord, a microphone foreground service, and a compatible on-device audio classifier (prefer YAMNet through MediaPipe; alternatives only if required and documented). Vico is the preferred chart library if compatible; Compose Media3 or a simpler suitable Android-owned playback mechanism. These are starting choices, not reasons to force an incompatible stack.
- Verify actual SDK availability, Android target/compile SDK, AGP, Gradle, JDK, dependency and model compatibility on the existing toolchain and the physical target. Pin compatible dependencies and model provenance/checksum; do not guess current versions.
- Single app module with cohesive audio, detection, recording/service, persistence, domain, and UI packages; isolate platform and model dependencies behind narrow interfaces for tests.
- No backend, training pipeline, sprawling dependency-injection framework, complex abstractions, or app runtime calls to OpenAI. The model named above is the development assistant only.
- Treat each milestone as a reviewable vertical increment. Implement one at a time; test and document it before beginning the next. Commit only if explicitly authorized; otherwise leave a clean reviewable diff and suggest a commit message.
- Use local synthetic or explicitly consented, license-compatible fixtures. Never put real bedroom audio, personal notes, secrets, release signing material, or device dumps with sensitive data in Git.
- Record evidence and blockers. Passing builds and mocked tests do not establish working device behavior.

## 3. Milestones and exit gates

### M0 — Foundation and repeatable builds

**Goal:** A small Android project can be built, tested, and installed reproducibly.

Deliverables:
- Inspect existing repository and AGENTS.md before creating anything; preserve existing work.
- Establish Gradle wrapper, Kotlin/Compose skeleton, dependency version catalog, app/package identifiers, license decision, .gitignore, and CI.
- Provide minimal navigation placeholders for Tonight, History, Trends, and Settings; no fabricated functional UI.
- Create README (purpose, status, prerequisites, Ubuntu build/install/test instructions, limitations), requirements/architecture, test plan, and this roadmap; keep AGENTS.md at repository root.
- Define a simple recording-session state model and test strategy for Android platform boundaries; configure deterministic local JVM tests and emulator/instrumented test support.

**Tests / exit gate:** Clean checkout builds debug APK; JVM tests and lint pass; installation/smoke launch on an available emulator or device, clearly recorded. CI runs build, unit tests and lint; instrumented suite is configured for available hardware/emulator (or documented as pending). No network permission unless demonstrably required; no production network service. If SDK or device unavailable, mark the applicable gate blocked, not passed.

**Temporary CI1 exception (2026-12-30).** Josh accepted the local M0 evidence while GitHub jobs waited for runners. Keep CI enabled and follow the [local verification plan](docs/TEST_PLAN.md#temporary-local-verification). This exception covers only the missing hosted run for M0. All later milestone gates remain in force.

### M1 — Reliable recording lifecycle and device feasibility

**Accepted (2026-12-30).** Local, emulator and hosted checks passed. Josh confirmed D1–D4 passed on Samsung, including the charging overnight run. The M0 CI exception has expired.

**Goal:** Capture microphone data for an overnight session without depending on a visible Activity.

Deliverables:
- App-visible start/stop with immediate recording after permission is granted; microphone foreground service, ongoing visible notification and stop action; explicit lifecycle/state transitions.
- Configurable automatic stop, single active session, monotonic elapsed time, wall-clock timestamps, recoverable session checkpointing, and safe finalization. Begin with bounded in-memory PCM; do not persist full overnight audio or arbitrary background recordings.
- Handle permission denial/revocation, microphone unavailability, duplicate starts, Activity recreation, screen lock, system termination, shutdown/relaunch, low storage, and exceptions. Do not secretly resume microphone capture after force-stop or reboot. Recover stale active sessions as interrupted and preserve only confirmed persisted progress. A stopped/interrupted session must never be shown as complete.
- Use a bounded audio pipeline and appropriate power management; do not blanket-disable battery optimizations or hold unnecessary resources.

**Tests / exit gate:**
- JVM tests for state transitions, auto-stop, clock behavior, repeated start/stop and fault recovery; instrumentation for permission, notification/service interactions, and UI recreation.
- Device: 15–30 minute screen-off recording, then at least one 8-hour overnight run on the Samsung target while charging; additional shorter screen-off unplugged run. Verify captured sample coverage or tracked gaps, elapsed time, resources released and correct stop result. Test supported interruption cases and verify recovery on next launch. Record battery impact, thermal observations, gaps and process interruptions; avoid raw sound in diagnostic logs.
- M1 can use a fake/classifier stub, but must not claim to detect snoring. Any unavailable physical-device evidence stays pending and requires user action.

### M2 — On-device detection and safe audio event storage

**Accepted by exception (2026-12-30).** [Fixed YAMNet rules and licence review](docs/DETECTION.md), asynchronous inference, compressed examples and SQLite migration are implemented. [Local verification](docs/TEST_RESULTS.md#m2-verification) detected four of five positive cases and flagged none of six negatives. Josh accepted the M2 gate with [Samsung D5–D6](docs/TEST_PLAN.md#samsung-m2) unverified. Real-world usefulness, noise and overnight resource use remain open. The exception applies only to M2 and leaves later device gates in force.

**Goal:** A stream of captured audio becomes timestamped suspected-snoring events and private playable clips.

Deliverables:
- Bundle an appropriate pinned YAMNet model and label mapping using a reproducible, license-compliant path; verify it includes snoring and relevant competing sounds. Use appropriate model input sample rate (expected mono 16 kHz; verify exact model). Model inference must work in airplane mode.
- Keep the microphone producer non-blocking relative to classification; use a bounded rolling audio buffer, defined backpressure/gap handling, and asynchronous inference. Save only accepted snippets; discard unrelated buffers. Short pre/post-roll only as needed; acknowledge false positives may still contain speech.
- Specify and version the confidence decision, overlapping-window handling, minimum event duration, max gap for grouping into episodes, and clip boundaries; no double-counting overlap. Store actual detected intervals separately from context clip duration. Do not expose user-configurable sensitivity in MVP.
- Categorize capture-relative intensity using a documented amplitude-based method, not classifier confidence. Neither intensity nor classification is calibrated medically.
- Store compact compressed clips in app-private non-backed-up storage, with timestamps, duration, relative intensity, detector version and safe linkage to session/event metadata. Ensure graceful fallback when audio saving fails; no stale references or unbounded memory growth.

**Tests / exit gate:**
- Deterministic tests of aggregation, boundary windows, overlap/merge, noise rejection logic with fake scores, missing samples, buffer overflow and clip bounds. Test that non-event audio is not persisted and that no complete session recording exists.
- Run real model against a small, labeled, legally usable fixture set covering snoring, quiet, speech, coughing, fan/ambient noise and overlapping sounds. Report simple TP/FP/FN, example false positives and false negatives, model version and thresholds; no inflated accuracy claims. If fixtures prove inadequate, document and ask for a small consented sample, not a custom research project.
- Run airplane-mode real mic detection on target and complete an overnight run with full inference; observe battery, dropped samples, latency, memory and clip storage.
- Practical gate: detections are useful enough for personal review and background noise does not routinely flood storage. If not, tune the fixed logic with evidence or report blocker; do not claim a clinically validated detector.

### M3 — Nightly review, corrections, and playback

**Goal:** A user can finish a recording and immediately understand the night.

Deliverables:
- Database schema and migrations for sessions, events/intervals, flags, clips, notes and detector metadata. Define explicit missing/expired playback states. Use Room transactions and safe cleanup/recovery for database/file consistency.
- Nightly summary: recorded duration, valid captured duration, estimated duration snoring, detected percentage, intensity, episode count, and longest episode. Label recording duration, not sleep time; display interruption/gaps transparently.
- Timeline graph with time axis and intensity; select an event to play its available clip. Give obvious indication of unavailable/expired audio.
- Reversible false-positive flag; exclude invalidated detections from statistics and graph by default, retain enough metadata to undo, and recalculate summaries and trends. Do not reconstruct expired audio.
- Persist results through app/process restart and handle no events, no available audio, and incomplete sessions.

**Tests / exit gate:**
- JVM tests for zero denominator/null semantics, all-invalidated events, overlaps, event-duration versus episode span, rounding, corrections/undo, gaps, midnight, DST, timezone changes, and known expected statistics.
- Room/instrumented tests for persistence, transactions, migrations, dangling files and interrupted session recovery. Compose tests for start/stop, review, selection, playback availability, and reversible correction.
- Device walkthrough: record, finish, inspect summary, play clip, mark false positive, restore, kill/relaunch, confirm data and metrics remain accurate. No invented demo data in production history.

### M4 — Lifestyle tracking, history, and comparisons

**Goal:** Understand personally relevant snoring patterns across multiple nights.

Deliverables:
- Built-in alcohol (proposed nonnegative number of drinks), position (side/back/stomach/mixed/unspecified), exercise and nasal strip (yes/no or unknown), plus notes. Custom factors with type-safe validation and defaults. Preserve historical factor IDs/values and label context when defaults, labels, or options change; archive rather than silently destroying historical meanings.
- Per-session values can be filled before recording or edited afterward; defaults do not retroactively change stored values.
- History with date/session list and summary; compare two selected nights. Trend chart with date ranges and metric selector; filter/group by built-in and custom factors, report sample counts and handle unknown/unset separately. For comparison without adequate data show a clear empty state, not an unsupported inference.
- No automated conclusions, causal claims or medical scoring.

**Tests / exit gate:**
- Domain tests with seeded sessions for date boundaries, multiple sessions, factor defaults and snapshots, custom factor validation, renaming/archival, filtered metrics and empty results. Exclude invalidated events properly.
- Database and UI tests for persistence and filter/compare behavior; verify calculations against a small hand-calculated fixture dataset.
- Device or emulator walkthrough with at least a week's synthetic metadata in a debug/test-only fixture (not production records): compare nights, change defaults, create custom factors, filter, view sample counts.

### M5 — Privacy, retention, storage, export and backup

**Goal:** Give users meaningful control over data without compromising offline privacy.

Deliverables:
- Setup asks about independent audio and numerical retention windows, with clear consequences; settings permit changes and preview/confirm destructive reductions where appropriate. Cleanup on appropriate app/session lifecycle events and scheduled best-effort background work (do not promise exact deletion while Android prevents execution). Expiring audio leaves event metadata/statistics available; deleting a session/statistics also removes associated clips. Allow deleting individual sessions and all data.
- Measure real stored audio bytes; warn at crossings of each 512 MiB milestone, avoid repeated warnings within the same band, re-arm after dropping below a band. A jump across multiple bands can yield one clear warning listing current usage. No artificial hard cap; gracefully handle actual insufficient disk space.
- CSV and versioned JSON statistics exports only: timestamps, durations, metrics, event metadata and optionally consented structured factor values; default exclude free-text private notes. Do not expose private file paths, audio bytes, clip identifiers that enable retrieval, or audio sharing intents. User selects destination explicitly.
- Local backup/restore (versioned JSON or equivalent, no audio; include metadata/settings/notes only with clear scope). Validate schema, size, duplicates, invalid data and safe replacement/merge behavior; default to explicit preview/confirmation. Never restore missing clips as playable. Reapply retention on restore and warn that externally saved copies are outside in-app deletion control.
- Exclude sensitive data from Android system cloud backup/device transfer as appropriate, use app-private storage, no internet permission or telemetry. A local export destination may be an external provider chosen by the user; do not upload autonomously.

**Tests / exit gate:**
- Clock-injected cleanup tests for independent expiration, exact boundaries, changed policies, deletion failures, and repeatable cleanup. Assert statistics survive audio expiry; deleting statistics removes related clips.
- Tests for exact 512 MiB crossing/de-dup/re-arm, low-storage behavior, CSV escaping, JSON schema, malformed restore, duplicate IDs, missing audio and no audio bytes/paths in exports or backups.
- Integration tests for transactional changes, atomic/best-effort cleanup and actual state afterward. Check merged manifest and backup rules; verify app offline behavior, no unexpected network permission, no production audio logs. Manual export/import round trip on target.

### M6 — User experience, resilience, release candidate

**0.7.0-rc1** is a personal test candidate. The current exception permits milestone progression based on passing emulation. Physical release confidence still requires the [Samsung checklist](docs/SAMSUNG_RC.md). See [release instructions](docs/RELEASE.md).

**Goal:** Produce a usable, privacy-first personal MVP on the actual supported device.

Deliverables:
- Consistent calm wellness UI, system/light/dark themes, readable graphs, accessible labels, scalable typography, contrast, clear permission/status/error/empty states, non-medical wording and minimal navigation.
- Finalize onboarding, settings, accessibility, documentation, reproducible release build instructions, dependency/model attributions, versioning, CI and changelog. Verify privacy and dependency licenses; choose app signing method and keep keys outside Git.
- Improve performance only where measured. Do not add unrelated features or tune for contrived benchmarks.
- Document known detection limitations, supported/tested devices, battery behavior, foreground notification, data ownership, and recovery limitations.

**Tests / release gate:**
- Full JVM, lint, available Compose/instrumented and CI suites pass; review all test skips/failures and migration paths.
- End-to-end on Samsung Android 17 / One UI 9.0: install; onboarding; airplane mode; overnight screen-off recording; stop/recovery; playback; correction; lifestyle filters; export/restore; retention; storage warnings; app restart. Run multiple representative overnight sessions (target three including one with ordinary background noise), capture operational evidence without sensitive content. Manually verify normal Android microphone indicator/notification behavior.
- Verify no crashes or unexplained recording gaps in completed runs, bounded clip storage/processing, UI usability, and no accidental audio export or backup. If some device tests are blocked, release status remains unverified; emulator success does not substitute for overnight physical-device testing.
- Produce debug APK for personal testing and a documented release APK procedure (or signed artifact only with user-authorized signing materials). Publish only if explicitly requested.

## 4. Testing strategy and gates

| Layer | What belongs here | Runs |
|---|---|---|
| Pure JVM/domain | Recording state, timestamps, interval merging, classification decisions, statistics, factor filters, retention, threshold crossings, serialization | Every relevant change / CI |
| Data integration | Room migrations, transactions, persistence, clip consistency, export/restore, cleanup | Every relevant change; CI emulator where feasible |
| Android instrumentation | Permissions, service lifecycle, notification, Activity recreation, platform storage | Relevant milestones; emulator/device |
| Compose UI | Navigation, accessible controls, review/correction, graph selection states, settings, filters | Relevant milestones |
| Real model fixtures | Actual classifier, representative positive/negative clips and mixed sounds | M2, and model/detection changes |
| Real Samsung device | Screen-off/overnight, interruptions, battery/heat, capture coverage, airplane mode | M1/M2, M6 and recording changes |

Mock hardware/model/platform dependencies where deterministic tests are appropriate, but do not mistake a mock for real hardware validation. Prefer small fixtures and targeted regression cases to large fragile test suites. Cover important decision branches; report any available coverage of domain logic and address uncovered critical paths rather than imposing an arbitrary project-wide percentage. Every meaningful bug fix gets a reproducible regression test where feasible.

Track each test using: ID, milestone/requirement, environment, command or manual steps, expected outcome, actual outcome, evidence/date, status (PASS/FAIL/BLOCKED/NOT RUN). For device tests record OS/device, app/model version, session length, whether plugged in, audio coverage/gaps, battery/heat observations, storage growth and result. Never require personal raw audio to be committed or shared. Use test-only data and redact screenshots/logs.

**Definition of done for every milestone:** build and relevant automated tests pass; device/manual gates have actual evidence or explicit blocked status; documentation agrees with actual functionality; no new sensitive logging or unnecessary permissions; no uncontrolled dependencies; roadmap status and test evidence updated; no untracked unintended changes. Do not move to the next milestone until this gate is satisfied or Josh explicitly accepts a documented exception.

## 5. Continuous documentation

Maintain these files as living records:

| File | Purpose / update trigger |
|---|---|
| README.md | Current functionality, status, screenshots only if real, build/install, test commands, privacy/limits; update whenever behavior, setup, dependencies or usage changes |
| AGENTS.md | Durable instructions for AI agents; update if workflow or engineering constraints change |
| ROADMAP.md | Milestone scope, progress, exit gates and links to evidence; update every milestone and any scope decision |
| docs/REQUIREMENTS.md | Traceable product requirements and acceptance criteria; update for approved scope/defaults |
| docs/ARCHITECTURE.md | Small diagrams, recording and classification pipeline, state boundaries, data flow, platform trade-offs |
| docs/DATA_MODEL.md | Schema, units, session/episode semantics, retention/corrections/export format |
| docs/TEST_PLAN.md | Test strategy, requirement IDs/test IDs and reproducible device procedures |
| docs/TEST_RESULTS.md | Latest milestone evidence and explicit pending/blocked manual tests |
| CHANGELOG.md | User-facing significant changes, fixes and limitations |

Use brief decision notes in architecture when choices have lasting impact; a separate ADR folder is optional only if necessary. No speculative documentation or claims of completed features.

## 6. Progress tracking

The [UX redesign plan](docs/UX_PLAN.md) maps the 148 audit items to reviewable phases. Phase 1 implements shared formatting and adaptive navigation. See the [local checks](docs/TEST_RESULTS.md#ux-phase-1). The existing M6 hardware gate remains open.

Post-M6 maintenance follows the [SonarQube verification record](docs/TEST_RESULTS.md#sonarqube-follow-up). The five phases cover cleanup, audio storage, recording, document writing and Compose screens. Room column naming and the Samsung release gate remain unchanged.

| Milestone | Status | Evidence |
|---|---|---|
| M0 Foundation | Accepted with temporary CI1 exception | [Results and cold-start regression](docs/TEST_RESULTS.md) |
| M1 Recording lifecycle | Accepted | [Results including Samsung confirmation](docs/TEST_RESULTS.md#m1-verification) |
| M2 Detection | Accepted by exception | [Local results and unverified D5–D6](docs/TEST_RESULTS.md#m2-verification) |
| M3 Nightly review | Local gate passed, hardware assumed | [Evidence](docs/TEST_RESULTS.md) |
| M4 History/lifestyle | Local gate passed, hardware assumed | [Evidence](docs/TEST_RESULTS.md) |
| M5 Privacy/data management | Local gate passed, hardware assumed | [Evidence](docs/TEST_RESULTS.md) |
| M6 Release candidate | Local and hosted checks passed, hardware assumed for progression | [Evidence](docs/TEST_RESULTS.md#m6-verification) |

Suggested review cadence: request a focused Codex review after each milestone, with additional scrutiny for recording service lifecycle, concurrent buffer/file handling, statistical correctness and privacy. Keep a separate next-milestone prompt short because project context is already in the repository. First milestone should not implement the entire product; build the small foundation and prove it works, then proceed to recording feasibility.
