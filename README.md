# SnoreTrace

[![Android](https://github.com/theshoeman1224/SnoreTrace/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/theshoeman1224/SnoreTrace/actions/workflows/android.yml)

An offline Android snoring journal in early development. Intended for personal reflection only. It cannot diagnose sleep conditions.

**M0 · 0.1.0 debug** opens Tonight, History, Trends and Settings. These tabs are placeholders. Selection survives activity recreation. There is no recording, detection, storage of journal entries, analytics, login or network service. The APK requests neither internet nor microphone permission. System backup is disabled.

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

## Temporary local verification

GitHub Actions jobs have been waiting for runners. While that continues, use the build, JVM, lint and privacy checks above for each code change. Run the connected tests below for UI or Android platform changes. Keep Actions enabled and report its result separately.

The [test plan](docs/TEST_PLAN.md#temporary-local-verification) covers clean milestone builds, emulator checks and when to revisit this policy. The [M0 results](docs/TEST_RESULTS.md#temporary-ci1-exception) record the approved exception for hosted CI.

## Install and test

Start one Android emulator (tested on API 37), or connect one authorized USB debugging device. API 26 is the configured minimum. Only API 37 has been exercised.

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n org.snoretrace.app/.MainActivity
./gradlew :app:connectedDebugAndroidTest
```

Use a test device. Connected tests can uninstall the debug app. Reinstall after testing if needed. Expect Tonight with a recording-unavailable message, no permission prompts and no sample results.

See the [roadmap](ROADMAP.md), [requirements](docs/REQUIREMENTS.md), [architecture](docs/ARCHITECTURE.md), [data model](docs/DATA_MODEL.md), [test plan](docs/TEST_PLAN.md), [results](docs/TEST_RESULTS.md) and [changelog](CHANGELOG.md). Project code uses [Apache 2.0](LICENSE).
