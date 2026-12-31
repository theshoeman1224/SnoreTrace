# Requirements

## UX Phase 1

R14 · U8 and E11 cover readable durations, shares, storage units, counts and recorded-zone labels. Distinguish missing and zero results from small positive values. Preserve the second-by-second live clock and access to precise coverage, gap and start information. Keep all four destinations visible at large text sizes. Display rounding must leave persisted data, calculations and exported values unchanged.

## M6 Release candidate

R13 · E10 and CI1 cover offline release packaging, accessible controls, persisted appearance and theme restoration. The [Samsung checklist](SAMSUNG_RC.md) consolidates D1–D8, accessibility and the three-night release gate. Emulator evidence is accepted for development progression. Hardware-only reliability remains unverified.

## M5 Data controls

R12 · U7 and E9 verify separate retention and irreversible deletion, real byte warnings at every 512 MiB, non-audio export, bounded backup, validated replacement with consent and no restored playable files. D8 covers the Android document picker.

## M4 Lifestyle and history

R11 · U6 and E8 cover snapshot defaults, validation, rename and archive, per-session edits, notes, two-session comparison and descriptive trends with unknown values and sample counts. No causal interpretation.

## M3 Nightly review

R10 · U4–U5 and E6–E7 verify interval union, elapsed and captured time, recorded-zone display, reversible whole-episode exclusion, private playback, unavailable clips and durable migration. Repeat D7 on Samsung.

[ROADMAP.md](../ROADMAP.md) defines the product scope and acceptance gates. M1 supersedes the M0 restrictions on recording and local session persistence in F2 and F4.

## M2 offline detection

M2 supersedes the transient-only audio rule in M1 R3 for bounded examples from accepted episodes. R1, R2, R4 and R5 still apply. See [fixed rules](DETECTION.md) and [verification](TEST_PLAN.md#m2-checks).

| ID | Acceptance | Checks |
|---|---|---|
| R6 | Pinned, licensed model and labels. Offline inference at 16 kHz. Report positive, negative and mixed fixture outcomes. | P2, E5, D5 |
| R7 | Bounded asynchronous processing, visible drop counts, no cross-gap windows, no duplicate overlap time. Version decisions and use relative PCM amplitude. | U3, E5, D6 |
| R8 | Persist only bounded suspected examples privately with independent interval metadata. Preserve detections on clip failure. Exclude audio from backup, logs and export. | U3, P2, E5 |
| R9 | Demonstrate useful real microphone detection in airplane mode and overnight without routine noise flooding storage. Record power, latency, memory, coverage and bytes. | D5, D6 |

Josh [accepted M2 by exception](TEST_RESULTS.md#m2-verification) on 2026-12-30. D5 and D6 remain unverified, including the hardware portions of R6 and R7 and the practical evidence for R9. The release gate still requires physical testing.

## M1 recording feasibility

| ID | Acceptance | Checks |
|---|---|---|
| R1 | Start only on explicit action from a visible app. Require microphone access and enabled notifications. Offer actionable denial and error states. Show ongoing recording and stop controls in the app and notification. | E2, E4, D1 |
| R2 | Single foreground recording survives Activity recreation and screen lock. Reject overlapping starts and stale stops. Stop manually or at a chosen monotonic limit, initially 12 hours. | U1, U2, E2, E4, D1–D3 |
| R3 | Use bounded transient PCM, track delivered samples, elapsed time and estimated missing duration. No saved audio, classifier, network, backup or telemetry. | U2, P1, E4, D1–D3 |
| R4 | Save session progress atomically. Preserve earlier attempts, distinguish stop, failure and interruption. Recover only durable progress without starting the microphone. Report storage errors. | U2, E2, E4, D4 |
| R5 | Release microphone, service and wake lock on stop or error. Verify 15–30 minutes screen off, at least 8 hours charging and a shorter unplugged test on Samsung. Record power, heat and gap observations. | U2, E4, D1–D4 |

See [test procedures](TEST_PLAN.md#m1-checks) and [M1 acceptance](TEST_RESULTS.md#m1-verification). See later increments above.

## M0 foundation

| ID | Acceptance | Checks |
|---|---|---|
| F1 | One Kotlin/Compose app with versioned build inputs, executable wrapper and debug APK from clean sources. CI builds both APKs, runs JVM tests and lint. | B1, CI1 |
| F2 | A fresh launch shows Tonight. All four sections open without fabricated data or enabled recording. Rotation retains selection. | E1, E2 |
| F3 | A single session requires startup before capture, can end during startup or recording, and cannot restart from a terminal state. | U1 |
| F4 | No networking, telemetry, recording or journal persistence. Disable backup and exclude app data from transfer. | P1, E1, review |
| F5 | Document setup, installation, limitations, architecture, tests, results and licensing. | Review |

**F1 verification (2026-12-30).** The [temporary CI1 exception](TEST_RESULTS.md#temporary-ci1-exception) allows M0 acceptance on local evidence while GitHub runners are unavailable. The hosted build and test requirements remain in F1 for reevaluation.
