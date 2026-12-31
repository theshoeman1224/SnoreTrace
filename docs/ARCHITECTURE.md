# Architecture

## M6 Release candidate

The journal routes a selected recording to Review before evaluating the current tab. Review owns selection and pending writes. Episode rows own their playback lifecycle. Settings delegates loading and saving defaults to FactorDefaults, while FactorEditor holds edits until Save.

JournalTheme applies an app-level Material 3 palette, matching system bar contrast and a scalable text hierarchy. JournalTabs measures the widest label at the current font scale and uses two rows when a single row would crowd the labels. Episode rows carry timestamps, relative intensity and span independently of the plotted marks. Trend bars have text values. The decorative landscape represents no measurements. [Release builds](RELEASE.md) use the same model and privacy checks as debug.

UX Phase 1 moves display formatting into `JournalFormat.kt`. The UI passes the device clock preference to JournalClock. History and Trends disambiguate start times against the entire list before filtering. Formatting happens after aggregation. Room, comparison calculations, clip timing, retention and the document writer continue to use the original quantities.

## M5 Data controls

Use the Room preferences table for policies and storage bands to coordinate database changes. Application serializes maintenance against starts and runs at startup, after stop and after changes. A [periodic JobScheduler job](https://developer.android.com/reference/android/app/job/JobInfo.Builder#setPeriodic(long)) requests best-effort daily cleanup. Re-register after reboot on next launch. No capture from a job. Commit metadata before unlinking. Retry orphan deletion at maintenance. [System document picker](https://developer.android.com/training/data-storage/shared/documents-files) grants access to a user-selected destination. Unencrypted copies are outside app control.

## M4 Lifestyle and history

Room stores defaults and each session’s independent factor snapshot. A Tonight override is in memory until Start, leaving Tonight discards it. Save it with the initial checkpoint. History reads one session at a time and keeps summaries. Compose draws labeled proportional bars for one series without a chart dependency. Reopening a tab reads fresh corrected results.

## M3 Nightly review

Use [Room 2.8.5](https://developer.android.com/jetpack/androidx/releases/room) with [KSP 2.3.6](https://github.com/google/ksp/releases/tag/2.3.6). Retain the checkpoint SQL on the Room connection. Read reviews in one transaction, update all runs in one statement. [MediaPlayer](https://developer.android.com/reference/android/media/MediaPlayer) prepares asynchronously and releases on pause, leaving the selection, errors and completion. Compose draws the timeline directly and exposes equivalent selectable rows.

One application module, namespace and application ID `org.snoretrace.app`. MainActivity hosts a Material 3 scaffold. Four peer tabs share one saveable selection. Tonight observes recording status and the latest detector report. All inference is local.

## Build decisions

- Follow [Android 17 setup](https://developer.android.com/about/versions/17/setup-sdk) for compile and target API 37. Minimum 26 is a provisional floor for native time and notification channel APIs. No older-device compatibility claim.
- [AGP 9.1.1](https://developer.android.com/build/releases/agp-9-1-0-release-notes) supports 37.0 with Gradle 9.3.1 and Build Tools 36.0.0. The wrapper pins the distribution SHA-256. Run with JDK 21 and compile to JVM 17. Use AGP's [built-in Kotlin](https://developer.android.com/build/migrate-to-built-in-kotlin) and [matching Compose compiler](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler) 2.2.10.
- The [catalog](../gradle/libs.versions.toml) pins [Activity](https://developer.android.com/jetpack/androidx/releases/activity) and aligns UI and test libraries through the [Compose BOM](https://developer.android.com/develop/ui/compose/bom). Retain the tested set together. Pin [Espresso](https://developer.android.com/jetpack/androidx/releases/test) explicitly for API 37 input handling.
- Use Apache 2.0 for original project code. Preserve upstream licenses for the wrapper and libraries. See [model and runtime provenance](DETECTION.md).
- Disable backup and supply [extraction rules](https://developer.android.com/identity/data/autobackup) for Android 12+ cloud and device transfers. Recheck on hardware before storing sensitive data.

## M2 detection

The AAC loop queues PCM and drains encoded packets under a single deadline. Each dequeued output buffer is released even if the muxer fails. Idle reconciliation first removes orphans, then clears broken links without discarding event data.

```text
AudioRecord → transient PCM → trySend → 32-block channel → Detector ↔ YAMNet
     │                                          accepted interval │
     └──── session checkpoints → SQLite ← metadata + optional AAC example
```

The M1 capture loop below still owns microphone access and session state. [Analysis](../app/src/main/java/org/snoretrace/app/domain/Analysis.kt) receives owned copies of up to 3,200 mono frames. A full channel drops the incoming block, counts skipped frames and leaves the reader free to continue. Up to 204,800 PCM bytes can wait in the channel. The consumer holds a rolling window and one bounded clip buffer. It never accumulates a night in memory.

The consumer runs as a child coroutine on Dispatchers.IO with one [LiteRT interpreter](DETECTION.md). It scores full windows in order, invokes the [pure detector](../app/src/main/java/org/snoretrace/app/domain/Detection.kt) and serially encodes accepted examples. Stop is checked again after potentially slow saves. The loop snapshots time before releasing the mic and wake lock. It then closes the channel, drains queued work and publishes a final report before removing foreground state. A failure to load or run the model or save event metadata requests stop and leaves analysis incomplete. An unavailable encoder or failed file write permits metadata alone.

Each event transaction can advance the durable checkpoint but cannot rewind progress or change a terminal state. [MediaCodec](https://developer.android.com/reference/android/media/MediaCodec) and [MediaMuxer](https://developer.android.com/reference/android/media/MediaMuxer) produce mono AAC-LC at 16 kHz, target 32 kb/s, in M4A under `noBackupFilesDir/clips`. A five-second loop deadline limits polling. Platform calls or slow storage can still delay work. Startup reconciles files before another start. See [consistency and units](DATA_MODEL.md#m2-storage).

## M1 recording path (baseline before detection)

Each Recording.run call owns a fresh capture loop. Only a successful save advances its confirmed session. A failed save unwinds through microphone release and returns that last checkpoint with a storage error, even if release also fails. Normal termination always supplies an end reason.

```text
Tonight → permission result → SnoreTrace.start → RecordingService
       ← StateFlow          ← single worker   ← foreground notification
                                  ├─ AudioRecord → frame count → discard PCM
                                  └─ session checkpoint → private SQLite
```

- The [application](../app/src/main/java/org/snoretrace/app/SnoreTrace.kt) serializes commands on the main thread. One process-local pending ID authorizes one start. Neither intents nor restored UI state can recreate that authorization. On recreation while granting permissions, the user may need to tap Start again. A fresh process first recovers the latest checkpoint.
- Start a private [microphone foreground service](https://developer.android.com/develop/background-work/services/fgs/service-types#microphone) from the visible app. Use the manifest type, immediate notification behavior on API 31+, immutable intents and a session-specific Stop action. Require [notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission) on API 33+ as an app privacy choice. Check notification settings and presence during capture, allowing three seconds for posting. Return `START_NOT_STICKY`. No boot receiver or scheduled start.
- The service starts one blocking worker on Dispatchers.IO. [Coroutines Android 1.9.0](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.9.0) pins the version already resolved by Compose. An atomic stop request lets the worker close the microphone, save the outcome and remove foreground state even if the Activity is gone. Service destruction signals interruption. Process death relies on the next-launch recovery path.
- [Recording](../app/src/main/java/org/snoretrace/app/domain/Recording.kt) uses injected clocks, microphone, wait and store. Android supplies elapsedRealtime including suspend time. Poll nonblocking [AudioRecord](https://developer.android.com/reference/android/media/AudioRecord) with up to 80 ms idle waits. Request mono signed 16-bit PCM at 16 kHz, with the larger of the platform minimum and two seconds of native buffer. Reuse one 3,200-sample array. No stream, file or queue of prior audio. Negative reads, five seconds without data, mute or reported [client silencing](https://developer.android.com/media/platform/sharing-audio-input) stop capture. Client silencing is checked on API 29+. Health and progress checks run about once per second.
- A [partial wake lock](https://developer.android.com/develop/background-work/background-tasks/awake/wakelock/best-practices) keeps the read loop and deadline running with the display off. Release in cleanup with a fallback timeout of the selected duration plus 30 seconds. No power exemption request. Battery cost and OEM behavior need Samsung measurements.
- One small [SQLiteOpenHelper](https://developer.android.com/reference/android/database/sqlite/SQLiteOpenHelper) table provides atomic checkpoint writes with no build plugins. Keep the [schema](DATA_MODEL.md) behind SessionStore. M3 migrates this baseline to Room. Synchronous writes can delay reads or stopping during storage stalls. The native buffer absorbs short delays. Coverage estimates show the net sample shortfall. The location and cause of gaps remain unknown.
