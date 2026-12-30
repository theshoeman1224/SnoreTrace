# Session model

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
