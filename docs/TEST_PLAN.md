# SnoreTrace test plan

## UX Phase 1

- U8 · Run JournalFormatTest and NightTest. Check rounding around seconds, minutes and hours, unavailable and near-zero shares, individual and average episode counts, storage units, duplicate start times, midnight, year boundaries and both daylight saving transitions. Compare Review, History and Trends using the same frame counts.
- E11 · Run the connected suite. Check tab visibility and selection, elapsed time and coverage in both display modes, comparison and group labels, and raw Room, CSV and JSON values. Repeat JournalTest.allTabsAreFullyVisibleWithoutScrolling on a 320 dp wide disposable emulator at 200% text size.
- Compare synthetic short, overnight and interrupted recordings before and after, including two starts within a minute. Inspect light and dark appearances and both clock preferences. On Samsung, repeat the navigation and timing checks with enlarged text and TalkBack. Use **Show exact values** on Tonight for the [hardware checklist](SAMSUNG_RC.md).

## SonarQube follow-up

1. Run `bash scripts/test-prepare-fixtures.sh` with its valid and truncated fixture cases. PrivacyTest exercises absent, removable and blocked uncommitted files, including the warning and a successful maintenance retry.
2. DetectionStorageTest checks AAC playback and duration, rollback, missing clips and a truncated file. Reconcile twice and verify the detection survives without a file, link or byte count.
3. RecordingTest simulates release failure alone and during a failed checkpoint. Expect a microphone error in the first case and only the last durable checkpoint in the second. Repeat E4 with a one-minute limit.
4. PrivacyTest writes all three formats with zero and two sessions. Verify headers and insertion order, opt into structured factors, and check notes and text factors survive only in the backup.
5. In Compose, reject a duplicate label even with different case and extra spaces. Archive and reinstate a factor without changing its ID. Reopen a review after expiry and verify playback is unavailable, then change tabs.

## M6 Release candidate

E10 · Repeat the [local gate](TEST_RESULTS.md#m3-verification) and [release commands](RELEASE.md). Run both with populated and fresh disposable installations. Check setup and Tonight visually, verify theme selection through recreation and repeat at large system font scale. The [hardware checklist](SAMSUNG_RC.md) supersedes all historical build numbers and pending hardware procedures below.

## M5 Data controls

U7 · RetentionTest covers boundaries, policy changes, de-duplication, re-arming and CSV escaping. E9 · PrivacyTest checks real Room and filesystem state, sparse 512 MiB crossing, failed unlink retry, both export formats, invalid and oversized backup rejection, rollback and filtered restore. D8 · On a disposable installation, choose retention, save a short session, export CSV and JSON and back up to local Downloads. Inspect files privately, verify no audio links and notes only in the backup. Cancel restore once. Confirm replacement only on disposable data and check statistics, notes and unavailable audio. Delete the session and check usage. Delete external test files manually.

## M4 Lifestyle and history

U6 · Run LifestyleTest on JVM for defaults, invalid values, date boundaries, duplicate dates and corrected means. E8 · Run the connected suite with a synthetic seven-day series. Create a custom factor, change defaults, archive and rename, compare two sessions and filter Trends. Expect 10% vs 0%, with Yes averaging (0 + 40 + 60)/3, displayed as 33.3% for three samples. On hardware repeat with personal records, edit a note and check the saved values after reopening.

Use the [Ubuntu setup and commands](../README.md). Keep automated checks on disposable test targets. Never collect private audio or submit unredacted device logs.

## Temporary local verification

The temporary runner policy ended on 2026-12-30 after [M1 push and PR checks passed](TEST_RESULTS.md#m1-verification). Verify the [Android workflow](../.github/workflows/android.yml) on pushes and pull requests alongside these local checks.

| When | What to run locally |
|---|---|
| Each code or build change | Run the [README build commands](../README.md#build-on-ubuntu) for JVM tests, lint, both debug APKs and the packaged privacy check. |
| UI or Android platform changes | Also install and launch on a test device (E1) and run the connected suite (E2). With the desktop launcher already running, use `ANDROID_SERIAL=emulator-5580 ./gradlew :app:connectedDebugAndroidTest`. Reinstall after testing if needed. |
| Launcher changes | Run the script tests and fresh-boot checks in E3. |
| Each milestone | Start from a clean checkout, repeat the build offline with cached dependencies and `--offline --rerun-tasks`, and run applicable regression and device checks. Record commands, environment, results and gaps in [TEST_RESULTS.md](TEST_RESULTS.md). |

Only M0 CI1 has an approved exception for runner unavailability. Record a queued job as pending and an unavailable run as blocked. Investigate any build or test failure, including a failure reported after a merge. Local tests cannot establish hosted success. Samsung screen-off and overnight checks remain required starting at M1.

## M3 checks

**Local results in [TEST_RESULTS](TEST_RESULTS.md).** The [M3 exit gate](../ROADMAP.md#m3--nightly-review-corrections-and-playback) covers nightly review, playback and reversible corrections. The M2 hardware exception does not cover M3. Repeat B1, U1–U3, P2, E1–E5 and CI1 alongside the checks below. Keep synthetic records in tests only.

| Check | Procedure and expected result |
|---|---|
| U4 · JVM metrics | Run `:app:testDebugUnitTest`. Check the example below, overlapping intervals, rounding at display time, capture gaps and missed hops within an episode. Count each detected frame once. Exclude clip context and time between hits. Distinguish detected duration from episode span. With zero valid time, percentage is unavailable. With valid time and no accepted events, it is 0%. |
| U5 · JVM time and corrections | Cross midnight, both daylight saving transitions and a device time zone change. Verify stable elapsed durations, chronological offsets and labels in the recorded zone. Flag, undo and repeat. Confirm the same exclusions apply to summary and trend calculations, including when every event is flagged. |
| E6 · Room | Run `:app:connectedDebugAndroidTest` on a disposable emulator. Migrate v1 and v2 databases and reopen. Preserve existing sessions, intervals, detector metadata and clip links without inventing analysis for v1. Verify notes and flags survive restart, failed transactions roll back, and stale active sessions recover as interrupted without restarting capture. Reconcile orphan files. Missing or expired clips retain statistics and stay unavailable after undo. |
| E7 · Compose | Start and stop, open review, inspect recording time, coverage, gaps, intensity and timeline labels. Select an event and play its linked clip. Verify unavailable or expired clips cannot play and decoder failure is recoverable. Flag and restore an event, recreate the Activity and check totals and graph visibility. Cover no events, no audio, all flagged and incomplete sessions. |

### U4 worked example

Use a 60 s recording with 48 s of valid capture and a 12 s gap at the end. Give episode A one light interval from 5.00 to 5.96 s and episode B one loud interval from 20.00 to 21.44 s. Treat ends as exclusive. Use the same records for E6 and E7.

| Action | Estimated snoring | % of valid capture | Episodes | Longest | Default timeline |
|---|---:|---:|---:|---:|---|
| Initial | 2.40 s | 5% | 2 | 1.44 s | A and B |
| Flag B | 0.96 s | 2% | 1 | 0.96 s | A |
| Also flag A | 0 s | 0% | 0 | No episode | Empty |
| Restore both | 2.40 s | 5% | 2 | 1.44 s | A and B |

Recording time, valid capture and gap must stay unchanged throughout. Separately, two 480 ms hits separated by one 480 ms miss in the same episode yield 960 ms detected over a 1,440 ms span.

### D7 · Samsung nightly review

1. With everyone nearby consenting, install the M3 app APK using the [USB commands](#samsung-m2). Verify the installed build. Keep the connected suite off this phone. In airplane mode, start a short recording and use the D5 snoring example. Stop and verify the microphone indicator and recording notification clear.
2. Open the finished session. Record elapsed time, coverage, gaps, estimated snoring duration, percentage, intensity, episode count and longest episode. Select a timeline event and privately play its clip. If no playable event is captured, record the outcome and retry with the known example. Mark playback blocked if still unavailable.
3. Mark that detection as a false positive. Check that the default timeline hides it and the summary excludes its contribution. Force-stop the app from Android Settings and reopen. Verify the correction persists and recording stays off.
4. Restore the detection. Check the original metrics, timeline and playback. Force-stop and reopen again. Confirm the restored state persists without duplicate events or automatic recording.
5. Record the build, device model, Android and One UI versions, expected and observed values before and after correction and undo, playback and restart outcomes, and any blockers in [TEST_RESULTS.md](TEST_RESULTS.md). Omit audio, notes and raw logs. Report each check separately and leave unexecuted steps unverified.

## M2 checks

Repeat B1, U1–U2, E1–E3 and CI1. Use the M2 privacy expectations below in place of the M1 prohibition on stored audio.

| Check | Expected |
|---|---|
| U3 | JVM DetectionTest checks overlap, episode boundaries, amplitude, invalid scores, discontinuities, input ownership, saturation and continuous positives. RecordingTest also covers stops during writes and slow release. |
| P2 | Run `bash scripts/check-privacy.sh`. Check permission allowlist, backup flags, model checksum, licence files and absence of packaged audio. Review both extraction lists and ensure no raw audio logs, export or full-session file. |
| E5 | Connected tests exercise actual offline YAMNet, silence, optional labeled cases, v1 migration, private AAC encoding and muted playback, duplicate rollback, unwritable directory, orphan and missing file recovery. With snore2, save Stop before draining 25 queued blocks. Reopen and reconcile. Expect the manual stop, zero skips, one six-hop interval and one private clip with matching byte count and context bounds. |

Run `bash scripts/test-prepare-fixtures.sh` locally or in CI to check that all seven downloads use HTTPS URLs and restrict curl to HTTPS across redirects. The check substitutes curl and FFmpeg and needs no network or audio.

Use a disposable emulator as described in the README. Prepare fixtures only for [noncommercial local tests](DETECTION.md#development-fixtures-only). Install curl, unzip and FFmpeg with the Flite filter. Downloads happen on the host. The emulator can stay in airplane mode.

```bash
bash scripts/prepare-fixtures.sh
adb -s emulator-5580 shell cmd connectivity airplane-mode enable
ANDROID_SERIAL=emulator-5580 ./gradlew --offline :app:connectedDebugAndroidTest
grep -rho 'FIXTURE .*' app/build/outputs/androidTest-results/connected
```

Check XML for skips. Without prepared assets, `labeledFixtures` and `positiveFixtureDrainsAfterStopAndReopensWithOnePrivateClip` skip. Count a case as positive if at least one interval was accepted. Positives are snore1–4 and mixed. Count snore2 only once even though it also tests persistence. Report misses and false alarms including the exploratory mixed case. Do not draw general accuracy conclusions.

## Samsung M2

**D5 and D6 remain unverified under the [M2 acceptance exception](TEST_RESULTS.md#m2-verification).** To verify them, use the USB setup in [steps 1–2](SAMSUNG_M1_TEST.md#1-prepare-the-galaxy). The M1 privacy description no longer applies. On the trusted desktop run the following with one Samsung attached.

```bash
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d shell am start -W -n org.snoretrace.app/.MainActivity
adb -d shell dumpsys package org.snoretrace.app | grep versionName
```

For current checks use 0.7.0-rc1. Keep normal battery settings. Everyone nearby must agree to recording. Private examples may contain speech. Skip connected tests on this phone.

1. **D5 · Airplane mode.** Disable Wi-Fi and cellular data, select 1 min on Tonight and start. With ordinary fan noise only, expect no repeated detections. Repeat separately with a known snoring example near the microphone. For example, after preparing fixtures, play `ffplay -nodisp -autoexit -f s16le -ar 16000 -ch_layout mono -i app/build/test-fixtures/sounds/snore2.pcm` on the desktop at conversational volume a few times, spaced apart. Expect suspected episodes and saved clips on the positive run. Verify timer, notification, microphone indicator and release at stop.
2. **D6 · Overnight.** Check free space and battery, choose 8 hr, charge and lock for ≥8 hours. Allow automatic stop. Note ordinary background noise, heat, battery, interruptions and storage change. Compare process memory early and late using `adb -d shell dumpsys meminfo org.snoretrace.app | grep 'TOTAL PSS'` on a trusted desktop with USB charging and Stay awake off. Keep the screen locked. Report any missing readings.
3. **Before the next Start**, note model, Android/One UI, test ID, app version, limit, power, battery before/after, heat, memory readings, elapsed/coverage/gap, suspected episodes, clips and bytes, skipped duration, peak delay, stop reason and any warnings. Reopen and check the same result with recording off. Restore connectivity and debugging settings. Send only these observations.

Investigate crashes, early stop, incomplete analysis, missing audio, unexplained gaps or growing backlog. Confirm known snores are captured and noise does not routinely generate clips. Ask Josh about a small consented sample only if the available fixtures prove inadequate. No personal audio or raw logs are required.

## M1 checks

Historical checks for 0.2.0.

Repeat B1, U1, E3 script tests and CI1 below. E1 now expects Tonight with a time limit and Start, without any launch prompt. Use these additional procedures in place of the M0-only assumptions.

| Check | Procedure and expected result |
|---|---|
| U2 | Run `:app:testDebugUnitTest`. RecordingTest uses synthetic frame counts, clocks and failing writes. Check exact deadline, clock jumps, coverage, missing frames, early stops, stalls, loss of service or permission, initialization failure, release and checkpoint recovery. |
| P1 | Run `bash scripts/check-privacy.sh`. Expect only the microphone, foreground service, notification, wake lock and app receiver permissions, a private microphone service and disabled backup with extraction rules. Review both exclusion lists, database fields, capture path and logs for audio or network I/O. |
| E2 | Run the connected suite on a disposable emulator. It grants runtime permissions and uses AudioRecord. Expect working navigation, notification Stop, Activity recreation during capture, duplicate rejection, second start, in-app Stop, notification removal, database reopen and immutable recovered outcome. |
| E4 | On a fresh emulator installation deny microphone and allow notifications. Expect settings guidance, no service. Retry and grant microphone. Select 1 min before a new run. Lock the screen for over a minute. Expect Stopped at time limit, advancing sample counts and released resources. Repeat D4 force-stop and permission loss. |

Optional targeted adb checks with one test emulator selected follow. For each interruption start a separate attempt and wait at least 15 seconds. Relaunch with the README command after **each** interruption. Expect Interrupted with only checkpointed time and no restart. Regrant through Start when prompted.

```bash
adb shell am force-stop org.snoretrace.app
# On a separate recording
adb shell pm revoke org.snoretrace.app android.permission.RECORD_AUDIO
# During recording and again after stopping, expect matches only while active
adb shell dumpsys activity services org.snoretrace.app | grep ServiceRecord
adb shell dumpsys power | grep 'PARTIAL_WAKE_LOCK.*SnoreTrace:Recording'
```

## Samsung checklist

Use the [step-by-step Samsung guide and results sheet](SAMSUNG_M1_TEST.md) for setup, installation, individual interruptions and troubleshooting. The guide groups the short checks together before the overnight run.

Use a phone where you have permission to test the microphone. Confirm the model, Android version and One UI version under Settings → About phone → Software information. With one authorized USB phone attached, run these commands from the repository root. The `-d` flag selects the USB device even if the emulator is open. Keep normal battery settings. Do not run the connected suite on this installation.

```bash
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d shell am start -W -n org.snoretrace.app/.MainActivity
```

1. **D1 · Screen off.** In airplane mode try denying access, then allow microphone and notifications. Choose 30 min. Start once, check the microphone indicator and notification, rotate and confirm one timer. Lock for 15–25 minutes while charging. Stop from the notification. Expect Stopped manually, increasing coverage, no remaining mic indicator or recording notification, and another start works.
2. **D2 · Overnight.** Choose 8 hr or longer, plug in, start and lock for at least eight hours. Allow automatic stop. Expect Stopped at time limit, elapsed close to the selected duration and coverage accounting for the run. Investigate any unexpected gap, interruption or continuing microphone use.
3. **D3 · Unplugged.** Disconnect charging and USB. Choose 15 min, start, lock for 5–10 minutes and stop on Tonight. Check the same release and coverage conditions as D1.
4. **D4 · Interruptions.** Use separate runs of at least 20 seconds each. Force stop from Android app settings, revoke microphone permission during capture, and restart the phone during capture. Before relaunch confirm no recording resumes. Reopen and check Interrupted with confirmed progress only. Also test disabling mic access with the system toggle if available. Expect a visible failure or interruption and no continued recording. Restore permissions and confirm a new run requires Start.

Record each result **before the next attempt**. Previous attempts are also available in History. Return model and OS versions once, then a line per run with test ID, app version, power source, selected limit, observed duration, displayed elapsed/coverage/gap, stop reason, release checks, start/end battery %, noticeable heat or thermal warnings, storage change and interruptions. Note any unavailable observations. No audio, personal details or raw logs are needed.

## M0 checks

| Check | Procedure and expected result |
|---|---|
| B1 | From clean sources, run the README Gradle build command. Expect both debug APKs and zero lint errors. Repeat with cached dependencies and `--offline`. |
| U1 | `:app:testDebugUnitTest` runs SessionStateTest. Check ordered startup, duplicate starts, early stops, interruption, failure and immutable outcomes. |
| P1 | Run `bash scripts/check-privacy.sh` after assembly. Inspect packaged permissions and backup flags. Review extraction XML for exclusions in both sections and sources for unexpected I/O. Revisit the microphone assertion at M1. |
| E1 | Use the README adb commands on an API 37 emulator. Expect install success, launch status ok and the Tonight placeholder without permission dialogs. |
| E2 | `:app:connectedDebugAndroidTest` on one running emulator. JournalTest must switch through every tab, verify hints and restore Trends on recreation. |
| E3 | Run `bash scripts/test-emulator.sh` to check AVD selection, cold-start RAM and rejection of an early app exit after `Status: ok`. On Ubuntu Desktop, run `./run-emulator.sh` from a closed emulator twice, closing the window between trials. Expect Tonight to stay visible for at least 30 seconds after the final success message. Tap History and verify the hint changes. Rerun with the window open to check reuse. |
| CI1 | On a push or PR, verify that the Android workflow builds both debug APKs, runs JVM tests and lint, and passes the packaged privacy script. The offline repeat, manual privacy review and connected tests run locally. |

Reports are under `app/build/reports/` and XML under `app/build/test-results/` and `app/build/outputs/androidTest-results/`. Do not commit logs or device identifiers.

For a black screen or early exit in E3, check `adb -s emulator-5580 shell dumpsys activity exit-info org.snoretrace.app` before closing the window. Look for [low-memory termination](https://developer.android.com/google/play/vitals/lmk) at the time of the failure. A live process alone cannot confirm that the UI responds.

Optional Samsung repeat for M0: confirm Android and One UI versions in Settings → About phone → Software information. Install and launch as in E1. In airplane mode tap all four tabs, rotate on Trends, and check selection remains on Trends. Report versions, pass/fail and any unexpected prompts. The emulator satisfies M0. Microphone and overnight evidence is required separately starting at M1.
