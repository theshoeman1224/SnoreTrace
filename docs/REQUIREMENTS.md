# Requirements

[ROADMAP.md](../ROADMAP.md) defines the product scope and acceptance gates. M1 supersedes the M0 restrictions on recording and local session persistence in F2 and F4.

## M1 recording feasibility

| ID | Acceptance | Checks |
|---|---|---|
| R1 | Start only on explicit action from a visible app. Require microphone access and enabled notifications. Offer actionable denial and error states. Show ongoing recording and stop controls in the app and notification. | E2, E4, D1 |
| R2 | Single foreground recording survives Activity recreation and screen lock. Reject overlapping starts and stale stops. Stop manually or at a chosen monotonic limit, initially 12 hours. | U1, U2, E2, E4, D1–D3 |
| R3 | Use bounded transient PCM, track delivered samples, elapsed time and estimated missing duration. No saved audio, classifier, network, backup or telemetry. | U2, P1, E4, D1–D3 |
| R4 | Save session progress atomically. Preserve earlier attempts, distinguish stop, failure and interruption. Recover only durable progress without starting the microphone. Report storage errors. | U2, E2, E4, D4 |
| R5 | Release microphone, service and wake lock on stop or error. Verify 15–30 minutes screen off, at least 8 hours charging and a shorter unplugged test on Samsung. Record power, heat and gap observations. | U2, E4, D1–D4 |

See [test procedures](TEST_PLAN.md#m1-checks) and [open gates](TEST_RESULTS.md#m1-verification). Detection, nightly review, trends and retention controls remain future work. The Samsung versions are user-reported until verified on hardware.

## M0 foundation

| ID | Acceptance | Checks |
|---|---|---|
| F1 | One Kotlin/Compose app with versioned build inputs, executable wrapper and debug APK from clean sources. CI builds both APKs, runs JVM tests and lint. | B1, CI1 |
| F2 | A fresh launch shows Tonight. All four sections open without fabricated data or enabled recording. Rotation retains selection. | E1, E2 |
| F3 | A single session requires startup before capture, can end during startup or recording, and cannot restart from a terminal state. | U1 |
| F4 | No networking, telemetry, recording or journal persistence. Disable backup and exclude app data from transfer. | P1, E1, review |
| F5 | Document setup, installation, limitations, architecture, tests, results and licensing. | Review |

**F1 verification (2026-12-30).** The [temporary CI1 exception](TEST_RESULTS.md#temporary-ci1-exception) allows M0 acceptance on local evidence while GitHub runners are unavailable. The hosted build and test requirements remain in F1 for reevaluation.
