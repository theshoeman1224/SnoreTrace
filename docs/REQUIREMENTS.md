# Requirements

[ROADMAP.md](../ROADMAP.md) defines the product scope and later acceptance gates. These are the M0 requirements.

| ID | Acceptance | Checks |
|---|---|---|
| F1 | One Kotlin/Compose app with versioned build inputs, executable wrapper and debug APK from clean sources. CI builds both APKs, runs JVM tests and lint. | B1, CI1 |
| F2 | A fresh launch shows Tonight. All four sections open without fabricated data or enabled recording. Rotation retains selection. | E1, E2 |
| F3 | A single session requires startup before capture, can end during startup or recording, and cannot restart from a terminal state. | U1 |
| F4 | No networking, telemetry, recording or journal persistence. Disable backup and exclude app data from transfer. | P1, E1, review |
| F5 | Document setup, installation, limitations, architecture, tests, results and licensing. | Review |

Recording reliability begins at M1. Detection, review, trends and data management remain future work. The Samsung target is user-reported until verified on hardware.
