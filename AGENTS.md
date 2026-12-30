# SnoreTrace — AI engineering instructions

## Mission

Build an original, private, offline Android snoring journal. This is a personal wellness tool, not a medical device, sleep study, or research project. Keep it simple, maintainable and usable. The user will use Codex with the selected OpenAI 6.3 Astra model for initial development; no OpenAI runtime dependency is needed.

## Before modifying code

1. Inspect the repository, existing instructions, status/diff and build environment. Read ROADMAP.md and relevant docs. Preserve the user's work and conventions.
2. Work on one milestone or explicitly requested task at a time. Identify the applicable exit gate, requirements, and tests. Do not expand scope silently.
3. Prefer stable, supported Android libraries and a small Kotlin/Compose architecture. Verify SDK, library, build-tool and model requirements from official sources; pin compatible versions and record decisions. Do not invent APIs, tool output, test results, or device capabilities.
4. Make reasonable reversible choices autonomously. Ask only for important blockers, scope changes, destructive operations, signing credentials, or physical-device actions you cannot perform.

## Product invariants

- User-initiated, immediate recording; microphone foreground service; screen-off operation; stop manually or at configurable maximum duration. Recover partial data after interruption; never silently resume microphone capture.
- Fully offline operation; no server, login, internet permission, telemetry, or cloud backup. Do not record covertly; show active microphone/recording state.
- Prefer YAMNet/MediaPipe with fixed, documented detection config; change only for demonstrated compatibility or quality need. Save only suspected-snoring clips with bounded context. Non-matching audio stays transient in memory. No whole-night persisted recording, audio export, or audio in backups.
- Use relative light/moderate/loud amplitude, not medical severity or classifier confidence. Distinguish recorded time from actual sleep; estimate snoring, report coverage gaps and avoid double counting.
- False-positive corrections must be reversible and affect summaries/trends. Audio expiry does not remove statistics. Statistics expiry removes related audio. Missing/expired clips must be clearly unavailable.
- Independent retention policies; 512 MiB incremental storage warning, no app-imposed hard audio cap. Export/backup non-audio data only; no automatic sharing.
- Nightly metrics, clip playback from timeline, two-night comparison, trends and lifestyle filtering. Built-in alcohol, sleep position, exercise, nasal strips; custom factors and notes. Snapshot defaults per session. Minimal modern wellness UI.
- No clinical claims, diagnostic sleep features, model training, partner identification, delayed/scheduled start, sensitivity setting, automated conclusions, watch/Health Connect, iOS, backend or paid services without approved scope change.

## Implementation

- Prefer single app module, Kotlin, Compose/Material 3, Room, DataStore, AudioRecord, Android foreground service, minimal dependencies; Vico if verified compatible. Keep domain logic independent of Android where practical.
- Use small readable functions, clear domain names, explicit units/time bases, bounded buffers, structured concurrency, safe cancellation, transactional persistence and explicit error/query states. Avoid needless architecture and premature optimization.
- Prefer monotonic elapsed time for recording durations/timeouts and wall-clock timestamps for display. Handle duplicate starts, overlapping audio windows, clock/timezone changes, and missing samples.
- Never commit sensitive audio, real personal notes, secrets, signing keys, or unredacted device logs. Do not log raw audio or personal details. Use synthetic or properly licensed/consented fixtures and verify model/dependency distribution rights.
- Do not overwrite or revert unrelated changes. Do not commit, push, publish, or access credentials without authorization.

## Testing and verification

- While GitHub runners are unavailable, follow the [temporary local verification plan](docs/TEST_PLAN.md#temporary-local-verification). Record local evidence and hosted status separately. Josh approved the runner availability exception for M0 CI1 only. Revisit it when hosted execution resumes or at the next milestone review. Investigate actual failures and retain all physical-device gates.

- Automatically select and write tests for each significant feature and fix. Test normal operation, edge cases, failures and persistence. Use deterministic pure JVM unit tests for domain logic, Room tests for migrations/data consistency, Android instrumentation/Compose tests for platform and UI behaviors, and small real-model fixtures for detection.
- Run relevant tests, lint and debug build before reporting completion. Typical wrapper tasks: :app:testDebugUnitTest, :app:lintDebug, :app:assembleDebug; verify actual task names. Use :app:connectedDebugAndroidTest when an appropriate device/emulator is available. CI should reproduce these checks as feasible.
- Report actual executed commands, outcomes and unrun tests. A fake classifier or emulator cannot prove real overnight microphone/machine-learning operation. Physical target is a Samsung device running Android 17 / One UI 9.0 as reported by Josh; verify it when available. Provide precise manual test steps if no device access, mark that gate BLOCKED/NOT RUN, and do not claim it passed.
- Add a regression test for meaningful fixes. Cover critical logic and failure paths; don't chase a cosmetic project-wide coverage percentage. Check that user data remains private and non-audio exports cannot leak clips.

## Documentation is part of done

- On every significant change, update README.md and any applicable docs in the same change. Keep what can actually be done, install/run/test commands, known limitations, privacy and feature status accurate.
- Update ROADMAP.md progress and gates, docs/REQUIREMENTS.md, docs/ARCHITECTURE.md, docs/DATA_MODEL.md, docs/TEST_PLAN.md, docs/TEST_RESULTS.md, and CHANGELOG.md as applicable. Do not rewrite unrelated docs mechanically; explain when a particular doc is unaffected.
- Include actual test evidence and explicitly distinguish assumptions, proposals, failures and blocked verification from completed work.

## End-of-milestone report

Summarize:
1. Milestone and implemented behavior; key files/decisions.
2. Actual tests/build/lint with PASS/FAIL/BLOCKED/NOT RUN and supporting evidence, including physical tests if applicable.
3. Documentation updated; any unresolved risk or assumption.
4. Reviewable diff summary and suggested commit message; no commit unless authorized.
5. Next milestone and whether its predecessor exit gate is met.

Stop at the current milestone, even if time remains. Do not impersonate the user's physical device or count tests that haven't run. Ask Josh to complete the concise device checklist when necessary and wait for evidence or explicit acceptance of an exception before claiming the gate is done.
