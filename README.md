# SnoreTrace

[![Android](https://github.com/theshoeman1224/SnoreTrace/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/theshoeman1224/SnoreTrace/actions/workflows/android.yml)

An offline Android snoring journal for personal reflection. It cannot diagnose sleep conditions.

**M6 · 0.7.0-rc1 · Release candidate** System, light and dark themes, larger text support, revised onboarding and timeline labels. The [release guide](docs/RELEASE.md) covers unsigned builds, checks, attribution and personal signing. See [local results](docs/TEST_RESULTS.md) and the [Samsung checklist](docs/SAMSUNG_RC.md). Hardware results after M1 remain unverified.

**[UX Phase 1](docs/UX_PLAN.md) · Unreleased.** The journal rounds durations and percentages on screen. A positive duration under one second appears as “<1 sec”. On Tonight or in Review, tap **Show exact values** for elapsed time, coverage, estimated gap and the start time with its UTC offset. The live timer still shows seconds. Times use the recording's zone and your 12/24-hour setting. Tabs wrap into two rows when the labels need more room. Stored and exported measurements retain their precision.

**Before recording**, get permission from everyone nearby. False positives and short context can include speech. Defaults are 7 days of audio and 365 days of statistics. Cleanup is best effort. Deleting statistics also removes clips. Usage warnings appear after recording or maintenance at each additional 512 MiB. Check free space before long runs. Exports omit notes. Backups include notes and defaults, never audio. Restoring replaces local data and removes local clips. Choose a trusted location for unencrypted copies, which may sync externally.

If a clip cannot be saved, goes missing or changes size, its detection can still appear without playback. SnoreTrace retries cleanup of leftover audio after recording and during idle maintenance. A cleanup warning means files may still be present.

## Try a recording

1. On Tonight choose **Stop after** (1, 15 or 30 minutes, or 1, 4, 8, 10 or 12 hours). The first default is 12 hours. A minute is enough to try automatic stop.
2. Tap **Start recording** and allow microphone and notifications. The app requires visible recording controls. If blocked, enable both permissions and the Recording controls channel in app settings, then tap Start again.
3. Leave the app or lock the screen. Use **Stop recording** on Tonight or in the notification, or wait for the selected limit. Dismissing or blocking the notification can interrupt capture.
4. Check the latest attempt’s outcome, elapsed recording time, sample coverage and estimated gap. After process loss or reboot, reopen the app to see saved progress. Recording never restarts automatically.
5. After stopping, tap **Review recording** to see detected time and select episodes for playback, correction and undo. Tonight shows suspected episodes, clips saved, audio size, detector skips and processing delay for the latest attempt. Missing clips and incomplete analysis are flagged. Sample coverage counts delivered frames, including silence. The app cannot measure time asleep.

The [fixed detector](docs/DETECTION.md) keeps one example per episode (up to 4.335 seconds of source audio). Other audio stays transient. The app checkpoints about every ten seconds and on detections. Crashes can lose pending work. System backup is disabled. No login, network permission, telemetry, audio export or whole-night file.

If a checkpoint cannot be saved, recording stops. After resolving the storage problem, retry recovery to see the last saved progress. Starting again requires another tap.

## Review and manage nights

- **History** opens prior recordings. Select Compare for two recordings with usable analysis. **Trends** shows one sample per recording and can group by a built-in or custom factor. These descriptions cannot establish causes.
- **Settings** manages themes, lifestyle defaults, custom factors and retention. Changes to defaults affect future recordings. Use **Lifestyle & notes** before starting or edit from review. Unsaved and pre-start values can be lost when leaving the screen.
- **Retention, export & backup** saves statistics as CSV or JSON, with optional structured factors. The separate metadata backup includes notes, text factors, preferences and correction flags. Backups are limited to 8 MiB and subject to [validation limits](docs/DATA_MODEL.md). The picker may offer online providers. Use local storage for offline operation. Deleting a recording removes its clips. Cleanup runs on launch, after recording and on a best-effort daily schedule.

Choose a unique name for each custom factor. To stop using one, open its default in Settings, tap **Archive** and save. **Reinstate** makes it available again. Existing recordings keep their original values.

With empty history, CSV contains only the column names and JSON has an empty sessions list. Opting into structured factors still excludes custom free-text values from both exports.

## Run on Ubuntu Desktop

From the repository root run `./run-emulator.sh`. On Josh's workstation no exports, sudo or Android Studio window are needed. The launcher finds the JDK and SDK, builds the debug APK, opens the existing Android 17 `Pixel_9_Pro` virtual device, waits for boot, installs and starts SnoreTrace. Wait for **SnoreTrace is open**. On a fresh boot the script checks for the app process ten seconds after Android reports `Status: ok`.

The launcher gives new `Pixel_9_Pro` instances [6 GiB of RAM](https://developer.android.com/studio/run/emulator-commandline#common) for this run only. With 3 GiB, Android sometimes stopped both SnoreTrace and the home screen during boot. If an older window freezes or goes black, close it and rerun the script to apply the change. Other AVD names keep their own memory settings.

Run it again to rebuild and reopen in the same window. Close the window to quit. New instances use a temporary systemd user service, software graphics, disabled audio and disposable storage. Changes disappear on close. The script targets only `emulator-5580` and reuses a matching AVD already on that port. Startup logs default to `~/.cache/snoretrace/emulator.log`.

On a new workstation first install the prerequisites below, enable KVM, install Android Emulator and create an API 37 virtual device in Android Studio Device Manager. Pass its name with `./run-emulator.sh AVD_NAME` if different.

## Build on Ubuntu

Install OpenJDK 21 (e.g. `sudo apt install openjdk-21-jdk`) and the [Android SDK](https://developer.android.com/studio) with Platform Tools, Platform 37.0 and Build Tools 36.0.0. Use Android Studio's SDK Manager or, with [command-line tools](https://developer.android.com/tools/sdkmanager) installed, run `sdkmanager "platform-tools" "platforms;android-37.0" "build-tools;36.0.0"` and review the license prompts.

From the project root, adjust these paths to your installation. On the original Ubuntu host the existing JDK is at `/snap/gradle/current/usr/lib/jvm/java-21-openjdk-amd64`.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/check-privacy.sh
```

Use the wrapper. First-time dependency downloads require connectivity. Once cached, append `--offline` to the Gradle command. App operation is offline.

## Verification

GitHub Actions builds debug and unsigned release APKs and runs JVM tests, lint, launcher tests, an offline fixture download check and packaged privacy checks on pushes and pull requests. See the [test plan](docs/TEST_PLAN.md) and [results](docs/TEST_RESULTS.md).

Run `bash scripts/prepare-fixtures.sh` before the full local connected suite. This requires curl and FFmpeg with Flite. The script downloads licensed samples for noncommercial testing only and requires HTTPS even on redirects. Without fixtures, the labeled cases and the positive clip persistence test skip. The bundled model works offline.

## Install and test

For the physical phone, follow the [Samsung RC checklist](docs/SAMSUNG_RC.md). Install only the app APK.

Use a disposable emulator for the connected suite. It grants permissions, starts the microphone briefly and can uninstall the debug app. The desktop launcher disables host audio. Only API 37 has been exercised. API 26 is the configured minimum.

```bash
adb devices
adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5580 shell am start -W -n org.snoretrace.app/.MainActivity
ANDROID_SERIAL=emulator-5580 ./gradlew :app:connectedDebugAndroidTest
```

Reinstall after connected tests if needed. Choose retention on first launch. Expect Tonight without permission prompts until Start. See [model, runtime and fixture credits](docs/DETECTION.md).

See the [roadmap](ROADMAP.md), [requirements](docs/REQUIREMENTS.md), [architecture](docs/ARCHITECTURE.md), [data model](docs/DATA_MODEL.md), [test plan](docs/TEST_PLAN.md), [results](docs/TEST_RESULTS.md) and [changelog](CHANGELOG.md). Project code uses [Apache 2.0](LICENSE).
