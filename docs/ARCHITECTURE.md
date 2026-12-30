# Architecture

One application module, namespace and application ID `org.snoretrace.app`. MainActivity hosts a Material 3 scaffold. Four peer tabs share one saveable selection. No navigation stack, database, service, network client or model is needed. The pure Kotlin session transition policy is tested separately and has no side effects.

## Build decisions

- Follow [Android 17 setup](https://developer.android.com/about/versions/17/setup-sdk) for compile and target API 37. Minimum 26 is a provisional floor for native time and notification channel APIs. No older-device compatibility claim.
- [AGP 9.1.1](https://developer.android.com/build/releases/agp-9-1-0-release-notes) supports 37.0 with Gradle 9.3.1 and Build Tools 36.0.0. The wrapper pins the distribution SHA-256. Run with JDK 21 and compile to JVM 17. Use AGP's [built-in Kotlin](https://developer.android.com/build/migrate-to-built-in-kotlin) and [matching Compose compiler](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler) 2.2.10.
- The [catalog](../gradle/libs.versions.toml) pins [Activity](https://developer.android.com/jetpack/androidx/releases/activity) and aligns UI and test libraries through the [Compose BOM](https://developer.android.com/develop/ui/compose/bom). Retain the tested set together. Pin [Espresso](https://developer.android.com/jetpack/androidx/releases/test) explicitly for API 37 input handling.
- Use Apache 2.0 for original project code. Preserve upstream licenses for the wrapper and libraries. Review notices before distribution. No model artifact selected or distributed.
- Disable backup and supply [extraction rules](https://developer.android.com/identity/data/autobackup) for Android 12+ cloud and device transfers. Recheck on hardware before storing sensitive data.

## Future boundaries

M1 should put microphone ownership in a user-started foreground service. UI observes state. Keep elapsed time, capture and checkpoint access replaceable for deterministic failure tests. Test permission, notification and process behavior on Android. M2 can consume bounded transient samples behind a classifier boundary. Introduce these dependencies only at their respective gates.
