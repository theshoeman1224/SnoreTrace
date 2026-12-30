# Changelog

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
