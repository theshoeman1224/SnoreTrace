# M1 verification

**2026-12-30 · 0.2.0 debug (2) · Acceptance BLOCKED.** Local build and emulator checks passed. Only the audio-disabled Pixel_9_Pro API 37 AVD was attached. No Samsung results. The [manual checklist](TEST_PLAN.md#samsung-checklist) remains required before M2.

Ubuntu x86_64, OpenJDK 21.0.13.1, Gradle 9.3.1, AGP 9.1.1, Platform 37.0 and Build Tools 36.0.0. Used a fresh local clone of `0e7dd07` overlaid with tracked and nonignored new sources from `git ls-files -co --exclude-standard`. Shared the installed SDK and Gradle caches. Also ran the offline build and connected checks from the working directory.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh
./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh
ANDROID_SERIAL=emulator-5580 ./gradlew --offline :app:connectedDebugAndroidTest
bash scripts/test-emulator.sh
```

| Check | Status | Evidence |
|---|---|---|
| B1 | PASS | Both clean builds executed 80 tasks, both APKs assembled. Lint 0 errors, 5 available-update notices for Gradle, AGP, Compose BOM, Kotlin compiler plugin and coroutines. Kept the tested versions. |
| U1, U2 | PASS | JUnit XML reports 3 state and 12 recording tests, zero skips or failures. Includes a backwards wall clock, elapsed jump, early and automatic stops, input failures, release, failed writes and recovery. |
| P1 | PASS | Packaged permission allowlist, private microphone service, backup disabled, extraction rules referenced. Reviewed exclusion XML, metadata-only schema and production sources. No audio persistence or logging, internet permission or export path. |
| E1, E2 | PASS | Installed with `adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk` and launched with `adb -s emulator-5580 shell am start -W -n org.snoretrace.app/.MainActivity`. Cold launch returned ok. Connected XML reports 2 JournalTest and 2 RecordingTest cases, zero skips or failures. Includes grant, both Stop controls, duplicate start, stale stop, Activity recreation, SQLite reopen and recovery. |
| E3 | PASS (script) | Launcher regression script passed. No launcher changes. Fresh emulator boot trials were not repeated. |
| E4 | PASS (emulator) | See [procedure](TEST_PLAN.md#m1-checks) and observations below. Virtual frames cannot verify audible sound or overnight reliability. |
| D1–D4 | BLOCKED / NOT RUN | Samsung unavailable. Android 17 and One UI 9.0 are user-reported. Screen-off 15–30 minutes, charging ≥8 hours, unplugged, reboot, interruption, real coverage, power, heat and resource checks remain open. |
| CI1 | PASS after SDK path fix | Both the [push](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52835124231) and [PR](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52835128535) for `7837078` passed JVM tests, lint, both APK builds and the packaged privacy check. |

### Merge verification · 2026-12-30

The [M0 merge](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52804012549) and [first M1 push](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52835020418) received runners but failed before Gradle. The shell could not find `sdkmanager` (exit 127). The workflow now uses `$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager`. After correcting YAML quoting, both hosted runs above matched local results. The temporary runner policy ended. The M0 exception remains historical.

Repeated the offline command above with `--rerun-tasks` from a clean `git archive` of `7837078`. All 80 tasks executed, 15/15 JVM tests passed, lint reported no issues and both APKs built. Privacy and launcher scripts passed. On a fresh read-only, audio-disabled API 37 Pixel_9_Pro AVD, installation succeeded, cold launch returned ok in 3,205 ms and the process remained present after ten seconds. The connected command passed 4/4 with no skips.

### Emulator observations

- Denying microphone while allowing notifications showed permission guidance. Granting on retry started recording. Inspected Tonight via UI Automator.
- Selected one minute, sent Android sleep key event 223, waited 63 seconds, then woke with 224 and dismissed the emulator keyguard. Stopped at time limit, elapsed 00:01:00, delivered 59.888 s, estimated gap 0.129 s. Service and active partial wake lock present during recording and absent afterward.
- Separate force-stop and microphone revocation trials each recovered Interrupted at 00:00:10. Coverage/gap were 9.920/0.123 s and 9.936/0.117 s respectively. No service, wake lock or automatic restart on relaunch. Revoking notification permission before the first periodic checkpoint recovered the startup checkpoint with zero frames.
- Enabling microphone privacy during recording with `adb shell cmd sensor_privacy enable 0 microphone` caused a visible microphone failure and released the service and wake lock. Restored the emulator setting with `disable 0 microphone`.

### Issues found and remaining limits

The first periodic checkpoint reused a timestamp up to one poll old (9,920 ms in the deterministic case). Snapshotting both counts and time at the write fixed the regression. A test double also incorrectly required buffer identity across separate attempts. It now checks reuse within one attempt. The initial manifest check rejected a zero-padded service type. It now accepts the packaged representation and checks service visibility. Subsecond coverage and gaps are visible after a one-minute trial exposed loss of detail with whole seconds.

Device storage exhaustion was simulated through failing writes. No actual full disk, OEM transfer, older API, physical microphone or battery test was run. Progress since the last successful write may be lost. A stalled storage operation can delay polling. No classification or audio clip functionality is present.

# M0 verification — 2026-12-30

Ubuntu 26.04.1 x86_64, OpenJDK 21.0.13.1, Gradle 9.3.1, AGP 9.1.1, SDK Platform 37.0 revision 2 and Build Tools 36.0.0. SnoreTrace 0.1.0 debug (1). See [expected outcomes](TEST_PLAN.md).

| ID | Result | Evidence |
|---|---|---|
| B1 | PASS | `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` in a new directory populated from `git ls-files -co --exclude-standard`. 80 tasks executed. Repeated with `--offline --rerun-tasks`, 80 executed. Both APKs assembled. No existing commit to clone, shared SDK and Gradle caches used. |
| B1 lint | PASS | 0 errors, 4 update notices for Gradle, AGP, Compose BOM and Kotlin compiler plugin. Kept the verified combination. |
| U1 | PASS | SessionStateTest XML reports 3 tests, zero failures, errors or skips. |
| P1 | PASS | `bash scripts/check-privacy.sh` passed. Only app-scoped dynamic receiver permission requested. Backup false, extraction rules referenced. Reviewed XML exclusions and sources. No OEM transfer experiment. |
| E1 | PASS | Read-only Pixel_9_Pro AVD, Android 17 API 37 x86_64. `adb install -r app/build/outputs/apk/debug/app-debug.apk` succeeded. `adb shell am start -W -S -n org.snoretrace.app/.MainActivity` returned ok, COLD, 693 ms on final copy. Inspected Tonight screen during smoke testing. |
| E2 | PASS | `ANDROID_SERIAL=emulator-5580 ./gradlew :app:connectedDebugAndroidTest` on same AVD. XML reports 2 tests, zero failures, errors or skips. |
| E3 | PASS | Ubuntu Desktop, 2026-12-30. `bash -n run-emulator.sh` and `bash scripts/test-emulator.sh` passed. Initial background process exited with its command session. Switched to a transient systemd user unit. `./run-emulator.sh` launched the GUI on emulator-5580, which remained active. E2 passed again (2/2). Rerunning the launcher reused the window, reinstalled and returned Status ok. JVM, lint, build and privacy checks passed again. |
| CI1 | Pending at initial local verification | See the public checkout results below. |
| Samsung | NOT RUN | No physical device connected. Optional for M0. Android 17 / One UI 9.0 remains user-reported. |

Initial test compilation failed on the unavailable v2 Compose test package. Used the rule API shipped with Compose UI 1.10.5. Both emulator tests initially failed in Espresso with a missing InputManager.getInstance method. Explicit Espresso 3.7.0 resolved this. Lint's backup warning prompted legacy and Android 12+ exclusions. Gradle packaged libandroidx.graphics.path.so without stripping symbols in debug.

M0 local build and emulator gate passed. No audio, model, persistence or overnight behavior tested or implemented.

## E3 cold-start regression — 2026-12-30

**Before fix — FAIL on both fresh boots.** On the API 37 Pixel_9_Pro Play image, `./run-emulator.sh` printed success with 3072 MiB of guest RAM. Within about four and six seconds respectively, `adb -s emulator-5580 shell pidof org.snoretrace.app` returned no process. Android's `dumpsys activity exit-info org.snoretrace.app` reported `LOW_MEMORY` both times. The low-memory killer also repeatedly terminated the Pixel launcher. Starting the same APK again on the settled emulator kept it in the foreground for the 16-second observation.

**After fix — PASS on two fresh boots and one reuse.** With `-memory 6144` on new default instances, `./run-emulator.sh` checked the process after ten seconds. For at least 32 more seconds on each boot, polling `pidof` and `dumpsys activity activities` every two seconds showed the same process and MainActivity on top. Both runs had zero SnoreTrace exit records. The first diagnostic command returned nonzero because grep found no exit record. A separate count confirmed zero. Android reclaimed the Pixel launcher once on the second boot (adjustment 100), with no foreground termination. Inspected Tonight on the first boot. Rerunning the script on the second instance reused the window and stayed in the foreground for another 16 seconds. Emulator taps on History and Tonight produced both expected hints, verified with UI Automator.

| Check | Result | Evidence |
|---|---|---|
| E3 | PASS | `bash -n run-emulator.sh`, `bash -n scripts/test-emulator.sh` and `bash scripts/test-emulator.sh`. The new early-exit case failed against the old launcher. The revised tests cover new default and custom AVDs, reuse, mismatches and early process loss. |
| B1, U1, P1 | PASS | `./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` executed 80 tasks. JVM 3/3, lint 0 errors and the same 4 version warnings. `bash scripts/check-privacy.sh` passed. |
| E2 | PASS | `ANDROID_SERIAL=emulator-5580 ./gradlew --offline :app:connectedDebugAndroidTest` passed 2/2 with no skips. |

The RAM override affects only desktop launches of the named AVD.

## Public checkout and acceptance checks — 2026-12-30

- **B1, U1, P1 — PASS.** Built the staged sources with the B1 command, repeated with `--offline --rerun-tasks`, and ran `bash scripts/check-privacy.sh` after each build. Lint reported zero errors and four version notices. Verified the wrapper JAR and distribution pin against [Gradle's checksums](https://gradle.org/release-checksums/#9.3.1).
- **Clean checkout — PASS.** Cloned [88c13ed](https://github.com/theshoeman1224/SnoreTrace/commit/88c13ed92b9a0323af74b415c5a75ac77af8f76b) over public HTTPS with Git credentials disabled. The B1 command with `--offline` executed 80 tasks using the installed SDK and cached dependencies. Both APKs built, JVM 3/3 passed, lint reported no issues and P1 passed.
- **E1, E2, E3 — PASS.** On the running Android 17 API 37 Pixel_9_Pro emulator, `ANDROID_SERIAL=emulator-5580 ./gradlew --offline :app:connectedDebugAndroidTest` passed 2/2 with zero skips. `./run-emulator.sh` reused the AVD and reinstalled the app. Android reported a cold app launch in 752 ms. UI Automator confirmed the Tonight hint and the Trends heading and hint through portrait → landscape → portrait. `bash scripts/test-emulator.sh` passed. Fresh emulator boot evidence is from the two earlier trials above.
- **F5 — PASS.** Reviewed setup, limitations, architecture, tests and Apache 2.0 licensing. No physical Samsung test was run or required for M0.
- **CI1 — PENDING at verification.** See the exception below.

## Temporary CI1 exception

On 2026-12-30 Josh accepted M0 on local evidence while GitHub runners were unavailable. At 17:33 UTC the [initial push](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52797180556) and [documentation push](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52798637935) were both queued with no steps executed. The cause was unconfirmed. Hosted CI1 remains unverified.

Additional local checks on `8715106` using the toolchain above passed.

- **B1, U1, P1.** The B1 command from a clean source archive with an empty Gradle user home executed 80 tasks in 91 seconds. Both APKs built, JVM tests passed 3/3 and lint reported zero errors and four update warnings. The offline repeat with `--rerun-tasks` passed. The privacy script passed after both builds.
- **E1, E2, E3.** On the running API 37 emulator, the offline E2 command above passed 2/2 with no skips. Reinstall succeeded and a cold app launch returned `Status: ok` in 967 ms. `bash scripts/test-emulator.sh` passed. The two fresh emulator boots are documented above.

See the [M1 reevaluation](#m1-verification) for the subsequent hosted failure and fix.
