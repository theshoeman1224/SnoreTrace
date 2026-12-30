# Changelog

## Unreleased — M0

- Temporarily accepted local M0 verification while GitHub Actions jobs waited for runners. Hosted checks remain enabled. See the [review plan](docs/TEST_PLAN.md#temporary-local-verification).
- Added a single-command Ubuntu desktop launcher for the Android emulator.
- Fixed a cold-start failure on the default Pixel emulator where Android ran low on memory and closed SnoreTrace and the home screen. The launcher now checks for early exits.
- Added the Android debug shell with four navigable placeholders, system light/dark colors and tab selection across activity recreation.
- Disabled system backup and excluded app data from cloud backup and device transfer.
- Added session state rules, build and test infrastructure. Recording and snoring analysis remain unavailable.
