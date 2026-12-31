# Session model

An uncommitted clip can be absent if encoding failed before creating it. Encoding failure and transaction rollback both attempt immediate removal. A failed unlink leaves an unreferenced M4A for the next idle reconciliation. This requires no database record or schema change.

## M6 Release candidate

The v4 preferences table adds theme values System, Light and Dark. Older v1 metadata backups without a theme use System. The stop limit follows the newest surviving attempt. No database version change.

## M5 Data controls

Retention uses exact 24-hour days from session start, inclusive boundary, zero for unlimited. Default audio 7 days and statistics 365 days. Expiry clears links and marks formerly available clips expired. Session deletion cascades. Measure actual M4A bytes on maintenance, persist current band and unacknowledged crossing. A multi-band jump gives one warning.

CSV repeats session metrics per interval, including excluded rows, with a blank interval for empty sessions. JSON SnoreTrace-statistics-1 groups events by session. Offsets are 16 kHz frames. Neither includes clip references or notes. Optional structured factors exclude text. SnoreTrace-backup-1 adds IDs, defaults, retention, notes and all factors. Backup limit 8 MiB and 400,000 JSON values. Strict parsing validates field names, IDs, units, states, derived totals and ordering before explicit replacement. Preserve insertion order, skip expired sessions, restore no files. A transaction failure rolls back the replacement.

## M4 Lifestyle and history

Room v4 adds preferences and a JSON array of factors per session. Empty arrays represent legacy recordings. Each factor has a stable ID, label, kind, choices, value and archive flag. Empty values mean unknown. Defaults include nonnegative drinks, position, exercise and nasal strips. Notes allow 4,000 characters. A sample is one usable analysis with positive coverage, even if several start on one date. Group means are unweighted. Ranges count calendar dates including today in recorded local dates. A missing episode contributes zero to longest-span trends.

## M3 Nightly review

Room v3 rebuilds v1/v2 with explicit indices and stable sequence numbers. Notes default empty. Excluded and expired flags default false. Group by session and episode start. Sum the union of included hits in start order, assigning overlaps to the earlier interval. Longest span includes internal misses. Divide by delivered frames capped at elapsed time, including detector skips. Zero coverage or legacy analysis gives no percentage. Keep the original zone for display. The journal shows offsets for repeated hours, offset changes and precise start times. Display rounding does not change the stored counts or document fields. A missing clip leaves the episode intact.

## M2 storage

Private SQLite `capture.db` version 2 extends the version 1 schema below. Upgrade adds nullable columns and the detections table without rewriting prior results. The foreign key is enabled on open. Room v3 migrates this historical schema.

| Field | Semantics |
|---|---|
| sessions.detector | Fixed rule and model ID `yamnet-1/r1`. Null for pre-M2 attempts, which have no detector report. |
| sessions.dropped_frames, max_latency_ms | Samples rejected by the bounded queue and maximum elapsed delay from enqueue through processing a block, also checking final flush time. Written after draining. Null means incomplete or unavailable. |
| sessions.reason | Adds Detection for a model or event persistence failure that stops capture. A failure during final drain can leave an intentional stop with incomplete analysis. |
| detections.session_id, start_frame | Composite key. Parent sessions.id, cascading delete. Start inclusive, end_frame exclusive. |
| episode_frame, intensity | First detected frame of the episode. Intensity is Light, Moderate or Loud per interval. See [fixed rules](DETECTION.md#fixed-rules). |
| clip_name, clip_start, clip_frames, clip_bytes | Optional private UUID filename, first source frame, source length in frames and actual encoded bytes. Only the first interval in an episode can own a clip. Null on failure or loss. |

Offsets use 16,000 frames per second from worker start. The running sample index advances even for dropped blocks. At an empty native read, if an additional shortfall exceeds 250 ms, advance the next offset by that shortfall. Discontinuous offsets reset overlap and grouping. This estimates gap location. Device buffering, small gaps and clock drift limit precision. For display add offset time to start_epoch_ms in the saved zone. Sum disjoint interval lengths only. Neither context nor intervening misses count.

Write the encoded file before committing its name. Insert metadata and conditionally advance active progress in one SQLite transaction. A failed transaction attempts file deletion. On recovery remove unreferenced M4As and clear missing or size-mismatched references without deleting detections. A same-size damaged clip may still be undecodable. A crash can discard uncommitted intervals or leave an incomplete analysis. The latest report counts distinct episodes and surviving examples. Expiry and export arrived in M5.

## M1 baseline

M1 keeps one metadata row per attempt in the private SQLite database `capture.db`, version 1. M0 had no database. The UI shows the latest attempt, selected by insertion sequence even when wall time moves backwards.

[SessionState](../app/src/main/java/org/snoretrace/app/domain/SessionState.kt) describes allowed transitions within one attempt.

| State | Allowed next states |
|---|---|
| Idle | Starting |
| Starting | Recording, Stopped, Interrupted, Failed |
| Recording | Stopped, Interrupted, Failed |
| Stopped, Interrupted, Failed | None |

Stopped means an intentional end, including cancellation during startup. Interrupted denotes lost continuity and Failed denotes an error. No outcome asserts a complete night. A new attempt needs fresh state.

## sessions

| Columns | Meaning |
|---|---|
| sequence, id | SQLite integer primary key and unique random UUID text used for command identity |
| start_epoch_ms, last_epoch_ms, zone | Wall-clock Unix milliseconds at request and latest observation, plus start zone ID for display. Wall-clock values may move backwards. |
| limit_minutes | Chosen duration, reused as the next default |
| elapsed_ms | Monotonic milliseconds from worker start, including setup and read gaps |
| frames | Cumulative mono samples delivered by AudioRecord |
| state, reason | SessionState name and nullable EndReason name. Manual or Limit gives Stopped. ProcessLost, ServiceLost, Notification or Permission gives Interrupted. Microphone gives Failed. |

Estimated coverage in ms is `min(elapsed_ms, floor(frames × 1000 / 16000))`. Estimated gap equals elapsed minus coverage. This is an aggregate. Delivered silence, clock drift and audio still buffered on stop can affect the estimate. No sleep or snoring metric is computed.

Insert Starting before opening the input. Update after startup, roughly every ten seconds, and after release. Each write is one SQLite statement. Updates require a nonterminal row. One worker and recovery before Start ensure only the newest attempt can be active. Recovery changes a stale active row to Interrupted with ProcessLost, preserving all recorded times and counts. No extrapolation across a restart.

Write failure stops capture, reports a storage error and blocks Start until recovery succeeds. A failed first insert leaves no new record. A failed update can leave the previous checkpoint active until recovery. There are no audio columns, clip files, expiry jobs, events or exports. Retain the version 1 rows for a future migration.
