# M0 test plan

Use the [Ubuntu setup and commands](../README.md) with synthetic state only.

| Check | Procedure and expected result |
|---|---|
| B1 | From clean sources, run the README Gradle build command. Expect both debug APKs and zero lint errors. Repeat with cached dependencies and `--offline`. |
| U1 | `:app:testDebugUnitTest` runs SessionStateTest. Check ordered startup, duplicate starts, early stops, interruption, failure and immutable outcomes. |
| P1 | Run `bash scripts/check-privacy.sh` after assembly. Inspect packaged permissions and backup flags. Review extraction XML for exclusions in both sections and sources for unexpected I/O. Revisit the microphone assertion at M1. |
| E1 | Use the README adb commands on an API 37 emulator. Expect install success, launch status ok and the Tonight placeholder without permission dialogs. |
| E2 | `:app:connectedDebugAndroidTest` on one running emulator. JournalTest must switch through every tab, verify hints and restore Trends on recreation. |
| E3 | Run `bash scripts/test-emulator.sh` to check AVD selection, cold-start RAM and rejection of an early app exit after `Status: ok`. On Ubuntu Desktop, run `./run-emulator.sh` from a closed emulator twice, closing the window between trials. Expect Tonight to stay visible for at least 30 seconds after the final success message. Tap History and verify the hint changes. Rerun with the window open to check reuse. |
| CI1 | On a push or PR, inspect the Android workflow. Expect B1, U1 and P1 to pass. Connected execution remains local. |

Reports are under `app/build/reports/` and XML under `app/build/test-results/` and `app/build/outputs/androidTest-results/`. Do not commit logs or device identifiers.

For a black screen or early exit in E3, check `adb -s emulator-5580 shell dumpsys activity exit-info org.snoretrace.app` before closing the window. Look for [low-memory termination](https://developer.android.com/google/play/vitals/lmk) at the time of the failure. A live process alone cannot confirm that the UI responds.

Optional Samsung repeat for M0: confirm Android and One UI versions in Settings → About phone → Software information. Install and launch as in E1. In airplane mode tap all four tabs, rotate on Trends, and check selection remains on Trends. Report versions, pass/fail and any unexpected prompts. The emulator satisfies M0. Microphone and overnight evidence is required separately starting at M1.
