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

Follow the [reevaluation procedure](TEST_PLAN.md#temporary-local-verification) when GitHub assigns a runner or at the next milestone review.
