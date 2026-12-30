# Initial Codex prompt — SnoreTrace

Use with Codex and the OpenAI 6.3 Astra model selected in your development environment, as requested by Josh. Place ROADMAP.md and AGENTS.md at the root of your SnoreTrace repository before starting. This is a prompt for the coding agent, not a model integration requirement.

---

You are my lead Android software engineer for SnoreTrace. I want you to take ownership of implementation, testing, documentation, and technical quality. I will review milestone results and make product decisions when necessary. I am using Codex with OpenAI's 6.3 Astra model as my starting development agent.

I want a reliable, straightforward, open-source personal wellness application, not a science experiment. Do not overengineer it. Avoid custom ML training, backend services, clinical analysis, expensive infrastructure, and speculative functionality. Use your tools to inspect, implement, build, test, and verify real results instead of merely proposing code.

## Project description

SnoreTrace records ambient audio while a user sleeps and estimates when snoring occurs. The app must operate locally and offline; no user accounts, internet requirement, analytics or cloud backup. It must start immediately when manually enabled in the app, continue with the screen off through a user-visible microphone foreground service, and stop manually or at a configurable duration. Preserve and flag partially completed sessions after interruptions. Our initial device is a Samsung phone running Android 17 / One UI 9.0 (user-reported). Verify actual tooling/device support; do not assume the correct versions are installed.

Use an existing on-device audio classification model, preferably YAMNet/MediaPipe, to distinguish suspected snoring from speech, coughs, fans and other common background sounds. Start with the simplest supported implementation. Store only short suspected-snoring clips with minimal context in private storage; discard unrelated audio. Never persist a complete overnight recording, implement audio export or include audio in backups. Classifications are estimates and intensity is relative (light/moderate/loud), not a medical measurement. Do not use model confidence as intensity or mistake recording time for sleep time.

The app should show a nightly timeline with playable clips, total snoring duration, percentage of actual valid recording time, intensity, count and longest episode. Users can mark false detections and undo the correction, with statistics automatically recalculated. Support history, comparisons of two nights and trend filters by lifestyle factors (no automatic causal interpretation). Built-in factors: alcohol, sleeping position, exercise and nasal strips. Support user-created yes/no, single-choice, numeric and text factors, nightly notes and configurable defaults snapshotted for each session. No need for partner-vs-user detection.

Onboarding and Settings must expose separate retention policies for audio and numerical data; propose 7 days audio, 365 days stats and a 12-hour automatic stop, but make them configurable. Audio expiration preserves statistics; statistical expiration removes associated audio. Warn once upon crossing each additional 512 MiB of audio storage, re-arm when usage falls below a threshold, and handle real low storage. No application-imposed storage cap. Provide CSV/JSON statistical data export and simple user-controlled local non-audio backups/restore; keep clips private and exclude them from Android backup. Use a modern minimalist wellness aesthetic, including dark/light/system appearance.

MVP exclusions: delayed/scheduled start, user-adjustable detection sensitivity, automatic lifestyle recommendations, sleep-stage or apnea diagnosis, sleep scoring, custom model training, iOS, Health Connect/smartwatches, cloud accounts, telemetry, partner identification, audio export.

## Engineering approach

- Read existing AGENTS.md and ROADMAP.md first, inspect working tree and installed toolchain. Do not overwrite work already in the repository. If these files are absent, create equivalent concise documentation from this prompt before coding.
- Prefer a native Android single-module Kotlin/Compose Material 3 application using Room, DataStore, AudioRecord, microphone foreground service, on-device YAMNet/MediaPipe, and a compatible chart library (Vico preferred). Verify current official documentation and APIs, model labels/license/checksum, Android SDK/Gradle/JDK compatibility; pin versions. Make justified substitutions if necessary and document them. This is guidance, not a requirement to import every dependency upfront.
- Keep domain logic testable, platform interactions isolated, dependencies limited, audio buffers bounded and lifecycle explicit. Prefer testable code and practical error handling to complex architectural frameworks.
- Own test design. Write meaningful automated tests and run them; add regression tests for important fixes. Separate deterministic unit tests, persistence/instrumentation/UI tests, small real-model fixtures, and physical overnight tests. Use debug/test-only synthetic data and approved fixtures, never sensitive bedroom audio in Git.
- Explicitly distinguish executed tests from blocked/not-run tests. If you lack a physical Android target, give me exact concise steps and expected evidence to run it myself. Do not pretend emulator or mocked results validate overnight operation.
- On all significant changes, update README and applicable requirements, architecture, data model, test plan/results, roadmap and changelog in the same change. Keep documentation accurate and avoid claiming planned features are implemented.
- Make routine reversible engineering decisions independently; ask me only when a material product decision, environment limitation, destructive action, physical-device step, or major trade-off requires it. Do not commit, push, publish, or access credentials without my explicit authorization.

## Milestone workflow

Follow ROADMAP.md: M0 foundation, M1 recording lifecycle/device feasibility, M2 detection and clip storage, M3 nightly review/corrections, M4 lifestyle/history, M5 privacy/retention/export/backup, M6 polish and release validation. Each milestone must have its own exit gate, reproducible test evidence, documentation updates and reviewable diff. Avoid starting future milestones before the current gate is complete or I explicitly accept an exception.

**For this initial task, implement M0 only.**

1. Inspect repository, instructions, existing files and development tools. Verify Android development toolchain requirements and identify blockers.
2. Establish or refine the minimal Android/Gradle project foundation with Compose, simple navigation placeholders, build/CI/test infrastructure, and appropriate packages/interfaces only as needed for a recording service later. Do not build a full UI or implement fake snoring results, live recording or ML detection yet.
3. Create or update README.md, AGENTS.md, ROADMAP.md, docs/REQUIREMENTS.md, docs/ARCHITECTURE.md, docs/DATA_MODEL.md (initial proposed model), docs/TEST_PLAN.md, docs/TEST_RESULTS.md and CHANGELOG.md. Make requirements and acceptance criteria traceable; document actual toolchain and open decisions, not speculative implementation.
4. Add a minimal meaningful smoke/unit test suite and instrumentation setup. Run available Gradle build, JVM tests and lint; run emulator/device smoke launch only if truly available. Set up CI to reproduce feasible checks. If a required dependency/SDK cannot be accessed, report the exact blocker rather than claiming a build succeeded.
5. Review the diff for simplicity, correctness, privacy, and scope. Check that docs and tests match what exists.
6. Stop after M0 and report implemented behavior, key files, executed commands and actual PASS/FAIL/BLOCKED/NOT RUN evidence, documentation changes, decisions/risks, any exact user action needed, suggested commit message, and whether M0 is ready for review. Do not implement M1 in this initial task.

When I approve a milestone, I will ask you to proceed with the next one. If the project is already underway, reconcile existing work against the roadmap rather than recreating it. Maintain the same engineering standards through all milestones.
