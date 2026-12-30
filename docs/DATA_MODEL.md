# Session model

M0 stores no session records, files or audio. Only the selected tab participates in Android saved UI state.

[SessionState](../app/src/main/java/org/snoretrace/app/domain/SessionState.kt) describes allowed transitions within one attempt.

| State | Allowed next states |
|---|---|
| Idle | Starting |
| Starting | Recording, Stopped, Interrupted, Failed |
| Recording | Stopped, Interrupted, Failed |
| Stopped, Interrupted, Failed | None |

Stopped means an intentional end, including cancellation during startup. Interrupted denotes lost continuity and Failed denotes an error. No outcome asserts a complete night. A new attempt needs fresh state.

Proposed for M1, subject to checkpoint design: session ID, start instant (epoch milliseconds), display zone, elapsed duration and confirmed coverage (monotonic milliseconds), terminal outcome and gaps as half-open offsets. Recovery should only reflect confirmed progress and must never resume the microphone. No schema, migration, event or export format exists yet.
