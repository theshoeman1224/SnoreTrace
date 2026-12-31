# SnoreTrace UX redesign plan

**Status — Phase 1 implemented, awaiting review.** See [verification](TEST_RESULTS.md#ux-phase-1). Phases 2–9 remain planned. The numbers beside each phase refer to the original UX audit. Work in order, one phase per reviewable change. Apply the [phase checks](#phase-checks) and stop for review after each phase.

The redesign should make three tasks easy when someone is tired. Start a recording, understand the morning result, and hear the relevant clip. Keep the moon illustration, navy and teal palette, four tabs and visible recording notification. Give each screen one main action or result.

## Scope

- Preserve recording, detection, statistical calculations, correction history, storage rules and file formats. Format values only at display time. Keep all data offline and never include audio in exports or backups.
- Keep interruptions, incomplete analysis, gaps, permission problems and deletion consequences visible where they affect decisions. Put precision and diagnostics behind **Recording details**. Keep the measurements needed for the [Samsung checks](SAMSUNG_RC.md) accessible.
- Use the existing Compose components and theme first. No new dependency or database migration is planned. Check compatibility and document any need before introducing either.

## Phase 1 — Shared formatting and navigation

**Audit 1–10.** Start in `Theme.kt`, `MainActivity.kt` and the display helpers used by `Tonight.kt`, `Review.kt`, `History.kt` and `PrivacyControls.kt`.

- Capture the current screens with synthetic data for comparison. Include a short recording, a full night, an interruption and several recordings on one date.
- Use hours and minutes for long durations, seconds for short events and “<1 sec” for positive subsecond events. Keep the live timer precise to seconds. Use whole episode counts, concise percentages, readable storage units and local clock preferences in the recorded zone.
- Distinguish zero, small positive values and unavailable data. Keep enough date, year or zone context to distinguish otherwise identical recordings.
- Set a shared visual hierarchy for results, captions, warnings and actions. Reduce header height, keep all tabs discoverable at large text sizes and use “recording” consistently for a journal entry.

**Exit check.** Test rounding boundaries, missing values, midnight, daylight saving transitions and duplicate dates. Compare the same recording across screens. Verify stored values and exported data retain their precision.

## Phase 2 — Tonight and recording details

**Audit 11–36, 147–148.** Update `Tonight.kt` and the recording status copy. Add the shared details view before removing any diagnostic readouts.

- Before recording, group **Stop after**, **Lifestyle & notes** and **Start recording**. Keep a brief consent and speech reminder. Show permission guidance when needed.
- During recording, prioritize microphone status, elapsed time and **Stop recording**. Keep the limit visible. If showing an expected stop time, derive it from remaining elapsed time and label it as an estimate.
- After stopping, show a compact, tappable last recording with estimated snoring and recorded duration. Use the same corrected summary as Review. Keep starting another recording easy.
- Move exact coverage, estimated gap, skipped time, peak delay, clip count, bytes and stop reason into details. Surface recording problems with a specific recovery action.

**Exit check.** A one-minute recording with no detections shows a clear result without a wall of zeroes. Check denial, manual stop, automatic stop, interruption, recovery, rotation and both Stop controls. Verify that reopening never starts the microphone.

## Phase 3 — Morning summary

**Audit 37–47, 144–145.** Reorder `Review.kt` around the question “How much snoring did the app detect?”

- Lead with date, estimated snoring duration, percentage of captured audio and recorded time. Remove the repeated progress card. Place the timeline next, followed by episode statistics, relative intensity breakdown, lifestyle and recording details.
- Use a labeled segmented intensity bar with an accessible text equivalent. Put the longest episode in the breakdown. Move deletion to a secondary location with explicit confirmation.
- Give distinct messages for no detections, all episodes excluded, unavailable analysis and partial results. Preserve interruption and gap information alongside affected results.

**Exit check.** Use the [worked example](TEST_PLAN.md#u4-worked-example) to verify 60 seconds recorded, 48 captured, 2.40 seconds detected and 5% share before rounding. Confirm exclusion and undo change the summary and Tonight together.

## Phase 4 — Timeline, playback and corrections

**Audit 48–61.** Make the timeline and episode list in `Review.kt` work together.

- Use short clock labels, a compact intensity legend and clear selection. Selecting a mark reveals and highlights its row. Provide an equivalent list route for dense marks and screen readers.
- Align time, relative intensity and episode duration. Show Play or the known unavailable state directly. Keep playback user-initiated. Use **Not snoring** and **Include again** and collapse excluded episodes without hiding the way to undo.

**Exit check.** Test crowded marks, midnight, expired, missing and damaged clips, stopping playback on navigation, correction, recreation and undo after restart. Verify excluded events leave the graph and summaries.

## Phase 5 — History and comparison

**Audit 62–79, 142, 146.** Separate browsing from comparison in `History.kt`.

- Make each recording a tappable row with date, estimated snoring, recorded duration and exceptional status. Offer **Compare** once. Show selection controls only in comparison mode.
- Compare two eligible recordings under date headings with aligned values and recording duration for context. Lead with snoring time and share. Allow replacing a selection deliberately.
- Link empty history to Tonight and offer an in-place retry after a read failure.

**Exit check.** Cover zero, one and two eligible recordings, same-day entries, interrupted recordings, selection across rotation, cancellation and return to the prior list position. Check that date headings remain associated with values at large text sizes.

## Phase 6 — Trends and lifestyle filters

**Audit 80–93, 143.** Replace the separate bars in `History.kt` with a chronological chart and accessible detail list.

- Lead with one selected metric, its average and recording count. Use concise dates, labeled scales and selectable values. Keep one sample per eligible recording, including multiple recordings on one date.
- Group date and metric choices above the chart. Put optional grouping and filtering behind **Filters**. Show active filters, plain-language averages, sample counts and unknown values. Explain exclusions when relevant and provide **Reset filters** for empty results.

**Exit check.** Reproduce the [seven-day example](TEST_PLAN.md#m4-lifestyle-and-history) and verify the three-recording mean rounds to 33.3%. Check one point, all zeroes, missing dates, unknown factors, corrections, empty ranges and a long history. Ensure the chart and list agree.

## Phase 7 — Lifestyle, notes and Settings

**Audit 94–114.** Restructure `Factors.kt` and Settings navigation before moving the data controls.

- Use concise drink entry, position choices and Yes / No / Unknown controls. Offer one unset position choice for new entries while preserving historical “Unspecified” values. Show limits and validation when needed.
- Keep notes reachable in long forms. Distinguish tonight's draft, a saved recording and future defaults. Make draft lifetime clear before navigating away.
- Group appearance, lifestyle defaults, privacy and storage, and About. Use aligned rows, collapse archived factors and retain attribution and limitations. Keep unavailable actions visible with a reason during recording.

**Exit check.** Test blank versus zero drinks, custom types, invalid input, archive and reinstate, old values, edits after recording and future-only defaults. Check keyboard navigation, rotation, cancellation and back navigation.

## Phase 8 — Onboarding, storage and data controls

**Audit 115–141.** Update `PrivacyControls.kt` and the storage warning in `MainActivity.kt`.

- Shorten setup, retain consent and estimate limitations, and keep both retention choices explicit. Use a full-width **Continue** action. Explain how history expiry limits clip retention.
- Show readable usage and a direct **Manage storage** action. Show retention previews when settings change and preserve exact deletion counts. Keep the existing 512 MiB warning behavior.
- Separate statistics export, backup, restore and deletion. Use one export action with a format selector and explicit lifestyle opt-in. Explain backup contents, size limits, destination risks and replacement consequences at the point of use. Name each destructive action explicitly.

**Exit check.** Test first launch without an early permission prompt, retention combinations, warning thresholds, cancellation and confirmation. On disposable data, verify export privacy, backup round trips, restore without playable clips and deletion behavior.

## Phase 9 — End-to-end review and release checks

Revisit all 148 items against the baseline. Walk through onboarding, recording, review, correction, comparison, filtering and data management in light and dark themes, with enlarged text, rotation and TalkBack. Check that a user can start, understand the result and play an available clip without opening diagnostics.

**Exit check.** Record outstanding audit items and regressions. Run the full [verification plan](TEST_PLAN.md) and release checks. Keep the [Samsung gate](SAMSUNG_RC.md), including the three overnight runs, open until supported by actual device evidence. Report emulator, hosted and physical results separately.

## Phase checks

1. Add focused regression tests for each changed behavior. Run the [local build and privacy checks](../README.md#build-on-ubuntu), including JVM tests, lint and both debug APKs. Run the connected suite on a disposable target with the documented fixtures.
2. Compare before and after using the same synthetic recordings. Check small screens, enlarged text, light and dark themes, accessible labels and error states. Keep real recordings, notes and personal screenshots out of evidence.
3. Update the roadmap, README, changelog, relevant requirements and test documentation as behavior changes. Record commands, outcomes, skips and blockers in [test results](TEST_RESULTS.md). Track hosted CI separately when available.
4. Present the diff and evidence for review. Stop after the current phase. Follow the [roadmap gates](../ROADMAP.md#4-testing-strategy-and-gates) for unresolved checks and explicit exceptions. Commit only when authorized.
