# UX Phase 1

2026-12-31 · R14 / U8 / E11 · JDK 21, Gradle 9.3.1 and a disposable Android 17 API 37 Pixel_9_Pro emulator. Host audio was disabled. The connected suite used airplane mode and the existing local sound fixtures.

```bash
./gradlew --offline :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest --rerun-tasks
bash scripts/check-privacy.sh
ANDROID_SERIAL=emulator-5582 ./gradlew --offline :app:connectedDebugAndroidTest
adb -s emulator-5582 shell am instrument -w -e class org.snoretrace.app.JournalTest#allTabsAreFullyVisibleWithoutScrolling org.snoretrace.app.test/androidx.test.runner.AndroidJUnitRunner
ANDROID_SERIAL=emulator-5584 ./gradlew --offline :app:connectedDebugAndroidTest
git diff --check
```

- PASS · 39 JVM tests, both debug APKs and the packaged privacy check. Lint had zero errors and two existing Gradle and Kotlin version notices.
- PASS · Separate tab test at 320 dp width, 200% text and dark appearance. All four destinations were visible in two rows and selectable. At the default Pixel width with 160% text, all four fit in one row.
- Visual review · A temporary instrumentation fixture populated four synthetic recordings, including an interruption and two starts within one minute. Compared Tonight, History, Trends, Settings and Review with the baseline. A duration of 07:42:22.521 displayed as 7 hr 42 min, a 64 ms gap as “<1 sec” and a 4.48% result as 4.5%. Only colliding list entries needed seconds. Checked 12-hour light and 24-hour dark layouts. Rechecked the compact layout after separating adjacent menu controls. The capture fixture and screenshots are outside the repository.
- During development, corrected a missing Compose annotation and a test bounds property that prevented compilation. The first full connected run passed 23 of 24 tests. The new CSV assertion expected an unquoted field. Updated the assertion to match the existing quoted numeric fields without changing export behavior.
- INTERRUPTED · The next run on emulator-5582 passed the corrected CSV test but lost the emulator during ReviewTest. Gradle received only 23 results. Repeated the whole suite on a fresh emulator-5584.
- PASS · Final run on emulator-5584 completed all 24 connected tests with zero skips, errors or failures, including precision in Room and both export formats, Review, comparison, Trends and navigation. `git diff --check` passed.
- NOT RUN · Hosted CI and Samsung hardware, including TalkBack and overnight checks. The [physical checklist](SAMSUNG_RC.md) remains open.

# SonarQube follow-up

2026-12-31 · [Cleanup](https://github.com/theshoeman1224/SnoreTrace/pull/6), [audio](https://github.com/theshoeman1224/SnoreTrace/pull/7), [recording](https://github.com/theshoeman1224/SnoreTrace/pull/8) and [documents](https://github.com/theshoeman1224/SnoreTrace/pull/9). SonarQube on main passed after phase 1 at `a71390e` with 23 findings and after phase 2 at `c1f1c6b` with 21. The 14 Room naming findings are outside this cleanup.

Local verification uses JDK 21 and the disposable API 37 Pixel_9_Pro on emulator-5582 in airplane mode with host audio disabled. Commands for each phase follow. The connected suite includes the local model fixtures. Physical Samsung checks are NOT RUN. Hosted checks are tracked separately on each pull request.

```bash
bash scripts/test-prepare-fixtures.sh
bash scripts/test-emulator.sh
./gradlew --offline :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease
bash scripts/check-privacy.sh
bash scripts/check-privacy.sh app/build/outputs/apk/release/app-release-unsigned.apk
ANDROID_SERIAL=emulator-5582 ./gradlew --offline :app:connectedDebugAndroidTest
```

1. Cleanup and fixture validation (S899, S7688) · PASS locally. 31 JVM and 19 connected tests, zero skips. Both APK privacy checks, builds and scripts passed. Lint reported zero errors and two version notices.

2. AAC encoding and clip reconciliation (S3776) · PASS locally. 31 JVM and 20 connected tests, zero skips, including playback and repeated recovery of a truncated clip. Both APK privacy checks, builds and scripts passed. Lint reported zero errors and two version notices.

3. Recording lifecycle (S3776, S6619) · PASS locally. 33 JVM and 20 connected tests, zero skips. Release failure alone and after a failed checkpoint passed before and after refactoring. Both APK privacy checks, builds and scripts passed. Lint reported zero errors and two version notices. E4 on emulator-5582 with a one-minute limit and screen off after start stopped at 60 s, with 59.904 s coverage, 0.096 s estimated gap, no detector skips, 8 ms peak delay and no remaining recording service. The shortfall’s cause is unconfirmed.

4. Export and backup headers (S3776) · PASS locally. 33 JVM and 21 connected tests, zero skips, including empty and multiple-session documents, structured factor opt-in and private text round trips. Both APK privacy checks, builds and scripts passed. Lint reported zero errors and two version notices.

5. Compose screens and navigation (S3776, S6511) · PASS locally. 33 JVM and 22 connected tests, zero skips. Verified duplicate labels, archive and reinstate, review selection, expired playback and changing tabs. Both APK privacy checks, builds and scripts passed. Lint reported zero errors and two version notices.

# Fixture download security check

2026-12-31 · [SonarQube shell:S6506](https://sonarcloud.io/project/issues?id=theshoeman1224_SnoreTrace&open=AaLKRd9pkNxXfLZ8TGCQ) · PASS locally. Hosted CI, SonarQube rescan and physical tests NOT RUN for this change.

- `bash scripts/test-prepare-fixtures.sh` failed before the fix and passed afterward. A separate loopback test with curl 8.18.0, FFmpeg and synthetic WAV data reproduced seven HTTP requests after HTTPS redirects. With the fix, curl rejected the first downgrade with zero HTTP requests. HTTPS redirects still worked.
- Ran `bash scripts/prepare-fixtures.sh` in a temporary copy. All 11 outputs matched the existing local fixtures byte for byte. `bash scripts/test-emulator.sh` and `bash scripts/check-privacy.sh` passed.
- `./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` passed with 31/31 JVM tests and two lint version notices. `ANDROID_SERIAL=emulator-5582 ./gradlew --offline :app:connectedDebugAndroidTest` passed 18/18 with zero skips on the disposable API 37 Pixel_9_Pro in airplane mode with host audio disabled.

# M6 verification

2026-12-31 · 0.7.0-rc1 (7) · PASS locally, physical verification NOT RUN. The owner authorized emulator passes for progression through M3–M6. No post-M1 Samsung result is inferred. See [hardware follow-up](SAMSUNG_RC.md).

- Ran the [M3 command set](#m3-verification) plus `./gradlew --offline :app:assembleRelease` and `bash scripts/check-privacy.sh app/build/outputs/apk/release/app-release-unsigned.apk` in the checkout and a fresh source copy. PASS for 31 JVM tests, lint, debug, test and unsigned release APKs, packaged checks and launcher tests. Working tree debug lint had zero errors and four dependency update notices. No new runtime permission. Checked manifest, extraction rules, metadata serialization and production logging.
- E1, E2, E5–E10 PASS. First run with an existing session exposed two navigation tests that assumed empty history. Matched expectations to the actual disposable database and waited for asynchronous loading. Repeated the full connected suite on populated and clean API 37 installations with 18/18 passed on each, no skips. Includes theme recreation, legacy migration paths and real model fixtures.
- E4 PASS on the emulator. With airplane mode enabled and host audio disabled, granted both permissions on emulator-5582, selected 1 min, started and sent KEYCODE_SLEEP after about four seconds. Woke after 64 seconds. Stopped at limit, 60.000 s elapsed, 59.936 s coverage, 0.064 s estimated gap, zero detector skips, 6 ms peak delay and zero clips. Short aggregate shortfall is compatible with read polling, cause unconfirmed. Visually checked setup, Tonight and system dark mode at font scale 1.6. No overnight or physical conclusions.
- `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` and POM review found 114 Apache license declarations and one inherited Guava license. Retained model, LiteRT and dependency notices. Signing, publication, TalkBack, desktop launcher cold boot and physical checks were not run. [M5 hosted PASS](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52906172429). [M6 hosted PASS](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52906852024) for `9456012`, including the new release build, privacy and launcher steps. Connected tests ran locally.

### M6 follow-up on the disposable API 37 emulator

- E4 · Denied microphone permission with notifications granted. Settings guidance appeared. Granted access on the next Start. Used `adb -s emulator-5582 shell am force-stop org.snoretrace.app` and, on a separate recording, `adb -s emulator-5582 shell pm revoke org.snoretrace.app android.permission.RECORD_AUDIO`. Both runs showed 16 seconds before interruption. Relaunch showed Interrupted, incomplete analysis, no active recording service, and checkpoints at 10.069 s and 10.077 s respectively.
- E9 · Forced the scheduled job using `adb -s emulator-5582 shell cmd jobscheduler run -f org.snoretrace.app 70`. Android accepted the request. This checks dispatch only. Deterministic expiry and file removal were checked in PrivacyTest.
- Saved CSV and JSON through the Android picker to emulator Downloads. Parsed the files and matched both sessions’ recorded milliseconds and stop reasons. Default exports contained no notes, factors, file references or audio. Previewing the M5 backup offered one session without audio. Cancel kept both interrupted sessions. Deleting one in review left the other. Delete all returned to first-run setup. Shut down the disposable AVD after the checks.

# M5 verification

2026-12-31 · 0.6.0 · PASS · M3 commands on API 37. 31 JVM and 17 connected tests with no skips. Initial E7 recreation timeout after adding a review control. Retained list position through loading and scrolled to the restore action in the regression test. Clean build, lint and privacy checks passed. Emulator picker round trip PASS. Saved a 5 s session to Downloads, preview showed 1 of 1 and History after replacement showed 5 s, zero episodes. D8 on Samsung NOT RUN. CI passed for [M3](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52905007472) and [M4](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52905423065).

# M4 verification

2026-12-31 · 0.5.0 · PASS · M3 local commands on the same emulator. 28 JVM and 14 connected tests with fixtures, no skips. Fresh offline build, lint, privacy and launcher checks passed. E8 uses synthetic sessions only. Physical repeat NOT RUN.

# M3 verification

2026-12-30 · 0.4.0 · PASS on Ubuntu, JDK 21, disposable Pixel_9_Pro API 37 with airplane mode and host audio disabled. 26 JVM cases and 13 connected cases, zero skips. U4–U5 and E6–E7 include 5% → 2% → 5%, Room upgrades, missing file, player start, damaged media and recreation. Existing tests cover capture, real fixtures and muted playback to completion. D7 NOT RUN on Samsung, assumed for progression per Josh. E4 and desktop cold boot were not repeated.

Commands for M3 and subsequent local gates, including a fresh copy of tracked and nonignored sources for the first three commands. Connected tests use the working tree with prepared fixtures.

```bash
./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh
bash scripts/test-emulator.sh
ANDROID_SERIAL=emulator-5582 ./gradlew --offline :app:connectedDebugAndroidTest
```

# M2 verification

**2026-12-30 · 0.3.0 debug (3) · Accepted by exception.** Josh explicitly accepted M2 with [Samsung D5 and D6](TEST_PLAN.md#samsung-m2) unverified. Only an emulator was connected during the acceptance review. M1 D1–D4 used the earlier recording path. There is no hardware evidence here for real microphone detection, noise-related storage growth, battery, heat, memory, latency or coverage with overnight inference. Later device gates remain in force.

### M2 acceptance review

Rechecked merge `6fb3d81` on the Ubuntu toolchain below. Used a clean `git archive HEAD` copy, then repeated with the two updated Android test sources. The working tree already had all eleven local fixtures. The disposable Pixel_9_Pro API 37 emulator had host audio disabled and airplane mode enabled. No production code, thresholds or dependency pins changed.

```bash
# Clean copy, before and after adding the test
./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh
# Clean baseline only
bash scripts/test-emulator.sh

# Working tree with prepared fixtures
export ANDROID_SERIAL=emulator-5582
adb shell cmd connectivity airplane-mode enable
adb shell cmd connectivity airplane-mode
./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest
bash scripts/check-privacy.sh
bash scripts/test-emulator.sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n org.snoretrace.app/.MainActivity
adb exec-out uiautomator dump /dev/tty

# Clean copy with updated tests, without fixtures
./gradlew --offline :app:connectedDebugAndroidTest
```

| Checks | Result | Evidence |
|---|---|---|
| B1, U1–U3, P2 | PASS | Both debug APKs built. 23/23 JVM tests passed. Clean lint reported no issues. Working tree lint had zero errors and four version notices. Packaged privacy and model hash checks passed. Rechecked embedded labels, manifest and backup exclusions. |
| E1–E3, E5 | PASS | Cold launch in 839 ms showed Tonight, the privacy warning, 12 hr and Start. Launcher script passed. Desktop cold boots were not repeated. Connected XML with fixtures showed 11/11 passed, zero skips. Without fixtures, Gradle printed 13 tests but XML listed 11 distinct cases, 9 passed and the two expected skips. |
| E5 positive clip | PASS | The new snore2 test saved Stop before draining the queue. After reopening SQLite and reconciling files, the manual stop remained, no samples were skipped, and one 2,880 ms interval linked to one private file with 3,375 ms of source audio. The [fixture results](#real-model-results) were unchanged. |
| CI1, E4 | NOT RUN in this review | No push or PR for these test changes. Prior hosted and emulator screen-off results are recorded below. |
| D5, D6 | NOT RUN / UNVERIFIED | Josh approved an M2-only exception. No physical observations were supplied. |

### Original M2 implementation checks

Ubuntu x86_64, OpenJDK 21.0.13.1, Gradle 9.3.1, AGP 9.1.1, SDK 37.0, Build Tools 36.0.0. Built a clean source copy from `git ls-files -co --exclude-standard -z` with the existing SDK and Gradle caches. Repeated offline. On the working tree, prepared [licensed test cases](DETECTION.md#development-fixtures-only) and ran on a disposable, read-only Pixel_9_Pro API 37 x86_64 AVD with host audio disabled.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh
bash scripts/test-emulator.sh
./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh

bash scripts/prepare-fixtures.sh
export ANDROID_SERIAL=emulator-5580
adb shell cmd connectivity airplane-mode enable
adb shell cmd connectivity airplane-mode
./gradlew --offline --rerun-tasks :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest
bash scripts/check-privacy.sh
bash scripts/test-emulator.sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n org.snoretrace.app/.MainActivity
```

| Checks | Result | Evidence |
|---|---|---|
| B1, U1–U3 | PASS | Both debug APKs built. XML reports 3 state, 14 recording and 6 detector tests, zero failures or skips. Clean lint 0 errors, 6 dependency update warnings. Offline working tree lint 0 errors, 4 update warnings. Kept the compatible pins. |
| P2 | PASS | Permission allowlist, private service, backup flags, bundled model SHA-256, notices and absence of packaged audio passed. Reviewed extraction exclusions, private paths and production code. No export, network or raw audio logging. OEM transfer not exercised. |
| E1–E3 | PASS | Installed and cold launched in 847 ms. UI Automator showed the clip warning before Start. Navigation, recreation, recording and recovery passed. Launcher script passed. Desktop cold boot trials not repeated. |
| E4 | PASS (emulator auto-stop) | Granted recording and notification permissions, selected 1 min via UI Automator, sent sleep key 223, waited 63 s, woke with 224 and dismissed keyguard. Stopped at limit 00:01:00, 59.904 s coverage, 0.097 s estimated gap, zero detector skips, 5 ms peak processing delay, no episodes or clips. No remaining service or recording wake lock. Initial UI query returned no controls, retried with ADB exec-out. M1 denial and interruption trials were not repeated. |
| E5 | PASS | ADB reported airplane mode enabled. Connected XML shows 10 passed, 0 skips (Journal 2, Recording 2, Detection 2, DetectionStorage 4). Includes real inference, upgrade, muted MediaPlayer completion, orphan recovery, missing clips, rollback and failed clip storage. |
| CI1 | PASS | Both the [push](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52897546932) and [PR #3](https://github.com/theshoeman1224/SnoreTrace/actions/runs/52897563300) for `6d0a22d` passed the Android workflow covering JVM tests, lint, both debug APKs and packaged privacy checks. |
| D5–D6 | OPEN / UNVERIFIED | Josh requested that the hardware gate remain open at merge. [Samsung checks](TEST_PLAN.md#samsung-m2) still need confirmation of airplane-mode microphone detection, background noise and overnight performance with inference enabled. |

Before merging [PR #3](https://github.com/theshoeman1224/SnoreTrace/pull/3), the offline build and scripts above passed again with 23 JVM tests and four lint update notices. `ANDROID_SERIAL=emulator-5582 ./gradlew --offline :app:connectedDebugAndroidTest` passed 10/10 with zero skips in airplane mode on a separate audio-disabled API 37 emulator. The fixture results below were unchanged.

After E4, `adb shell am force-stop org.snoretrace.app` and the launch command above restored the stopped result, zero episodes, zero bytes, zero detector skips and 5 ms peak delay. UI Automator showed Start recording. The temporary emulator was then closed.

### Real model results

MediaPipe YAMNet float32/1, standalone LiteRT 1.4.2, [yamnet-1/r1](DETECTION.md#fixed-rules). One decision per five-second case, positive if any central hop passes ≥0.35 and the competitor test. **TP 4, FP 0, FN 1, TN 6.**

| Case | Peak snore score | Accepted ms | Example clips requested |
|---|---:|---:|---:|
| snore1 | 0.9414 | 960 | 1 |
| snore2 | 0.9961 | 2880 | 1 |
| snore3 | 0.9961 | 2400 | 2 |
| snore4 | 0.9961 | 2400 | 2 |
| mixed snore1 + speech | 0.1094 | 0 | 0 |
| breathing | 0.1094 | 0 | 0 |
| quiet, synthetic speech, cough, fan proxy, wind (each) | 0 | 0 | 0 |

The first rule also vetoed breathing and missed snore1 (3 TP, 2 FN, 0 FP). Removing the parent-class veto recovered snore1. Speech masked the mixed case. There was no false positive in this small set. These are development cases reused for tuning, including related recordings and simulated fan noise. They cannot establish overnight usefulness, false-alarm rates or medical accuracy.

### Debugging observations

The first fixture configuration passed an unsupported directory provider to AGP. The test source set now uses its directories collection. New recording regressions exposed 161,280 frames instead of 160,000 after a manual stop during a save, and 63 seconds elapsed instead of 60 with slow release. Rechecking before reads and snapshotting before release fixed both. A failed clip directory was tested separately from failed checkpoint writes. A physically full disk and older Android versions remain untested.

# M1 verification

**2026-12-30 · 0.2.0 debug (2) · Accepted.** Josh explicitly confirmed all Samsung D1–D4 passed, including at least eight hours charging, and approved M2. This is user-reported hardware evidence. Exact model, per-run measurements, OS build and logs were not supplied. The clean offline repeat below also passed on merge `f7e14ce` with 15 JVM tests, lint, both APKs, privacy and launcher scripts.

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
| D1–D4 | PASS (Josh) | [Samsung checklist](TEST_PLAN.md#samsung-checklist) including screen-off, charging ≥8 hours, unplugged and interruption recovery. Android 17 and One UI 9.0 are user-reported. Applies to M1 only. |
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
