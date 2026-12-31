# Changelog

## Unreleased

- Simplify durations, percentages, counts, storage sizes and recorded-zone timestamps. Add optional exact timing readouts, a smaller header, clearer dropdowns and tabs that wrap when space is tight.
- Handle failed cleanup of incomplete clips during encoding and database rollback. Keep the detection when only audio saving fails.
- Simplify AAC encoding, recovery, checkpoint handling, document headers and Compose screens. Add regression coverage for storage failures, private text, factor edits and expired playback. Database and document formats are unchanged.

## M6 · 0.7.0-rc1 · Release candidate

System, light and dark themes, larger text support, revised onboarding and timeline labels. The [release guide](docs/RELEASE.md) covers unsigned builds, checks, attribution and personal signing.

## M5 · 0.6.0 · Data controls

Choose retention at setup. **Settings → Retention, export & backup** shows usage, previews expiry, exports statistics and restores metadata. Delete one recording in review or all data in Settings. Playback stays private.

## M4 · 0.5.0 · Lifestyle and history

Set defaults and add or archive custom factors in **Settings**. Edit **Lifestyle & notes** before Start or in review. **History** opens recordings and compares two sessions. **Trends** groups by factor and filters by value, time range and metric.

## M3 · 0.4.0 · Nightly review

Open **Review recording** after stopping for estimated snoring, intensity and the timeline. Select an episode to play its example, mark a false positive or restore it. Earlier recordings survive the Room upgrade.

## Unreleased — M2 (0.3.0 debug)

- Added offline YAMNet detection and one short, app-private AAC example per suspected episode. Clips can contain speech. There is no playback UI or automatic cleanup yet.
- Tonight shows the latest episode and clip counts, storage used, detector skips, peak delay and incomplete results. Upgrading keeps existing recording metadata.
- Recheck Stop and deadlines after checkpoint writes. Exclude microphone cleanup time from elapsed time and gaps.
- Added an airplane-mode test that drains queued YAMNet input after Stop and verifies the private clip and session after reopening the database.
- Josh accepted M2 by exception. Samsung checks passed for M1 only. Real microphone detection, background noise and overnight operation with inference remain unverified.

## Unreleased — M1 (0.2.0 debug)

- Added immediate microphone recording from Tonight, configurable automatic stop and a recording notification with a stop action.
- Show elapsed time, estimated sample coverage, gaps and the latest stop or interruption reason. After a restart, recover saved progress without reopening the microphone.
- Added permission and storage error guidance. Audio remains in memory only. Detection and playback are unavailable. Samsung overnight reliability is unverified.

## Unreleased — M0

- Temporarily accepted local M0 verification while GitHub Actions jobs waited for runners. Hosted checks remain enabled. See the [review plan](docs/TEST_PLAN.md#temporary-local-verification).
- Added a single-command Ubuntu desktop launcher for the Android emulator.
- Fixed a cold-start failure on the default Pixel emulator where Android ran low on memory and closed SnoreTrace and the home screen. The launcher now checks for early exits.
- Added the Android debug shell with four navigable placeholders, system light/dark colors and tab selection across activity recreation.
- Disabled system backup and excluded app data from cloud backup and device transfer.
- Added session state rules, build and test infrastructure. Recording and snoring analysis remain unavailable.
