package org.snoretrace.app.domain

import java.time.ZoneId
import java.util.UUID

const val SAMPLE_RATE_HZ = 16_000
const val DEFAULT_MINUTES = 12 * 60
val durationMinutes = listOf(1, 15, 30, 60, 240, 480, 600, DEFAULT_MINUTES)

enum class EndReason(val outcome: SessionState) {
    Manual(SessionState.Stopped),
    Limit(SessionState.Stopped),
    ServiceLost(SessionState.Interrupted),
    ProcessLost(SessionState.Interrupted),
    Permission(SessionState.Interrupted),
    Notification(SessionState.Interrupted),
    Microphone(SessionState.Failed),
    Detection(SessionState.Failed),
}

data class Session(
    val limitMinutes: Int,
    val id: String = UUID.randomUUID().toString(),
    val startEpochMs: Long = System.currentTimeMillis(),
    val lastEpochMs: Long = startEpochMs,
    val zone: String = ZoneId.systemDefault().id,
    val elapsedMs: Long = 0,
    val frames: Long = 0,
    val state: SessionState = SessionState.Starting,
    val reason: EndReason? = null,
) {
    init { require(limitMinutes in durationMinutes) }

    val limitMs get() = limitMinutes * 60_000L
    val coveredMs get() = minOf(elapsedMs, frames * 1000 / SAMPLE_RATE_HZ)
    val gapMs get() = elapsedMs - coveredMs
    val active get() = state == SessionState.Starting || state == SessionState.Recording

    fun recording(): Session {
        check(state.canTransitionTo(SessionState.Recording))
        return copy(state = SessionState.Recording)
    }

    fun end(reason: EndReason): Session {
        check(state.canTransitionTo(reason.outcome))
        return copy(state = reason.outcome, reason = reason)
    }
}

interface SessionStore {
    fun latest(): Session?
    fun save(session: Session)
}

fun SessionStore.recover(): Session? {
    val last = latest() ?: return null
    return if (last.active) last.end(EndReason.ProcessLost).also(::save) else last
}

interface Microphone : AutoCloseable {
    fun start()
    fun problem(): EndReason?
    /** Nonblocking mono PCM read. Zero means try again, negative means failure. */
    fun read(samples: ShortArray): Int
}

data class CaptureResult(val session: Session?, val storageFailed: Boolean = false)

/** Owns session transitions. Detection may also advance durable progress during capture. */
class Recording(
    private val store: SessionStore,
    private val microphone: () -> Microphone,
    private val elapsedRealtime: () -> Long,
    private val pause: (Long) -> Unit = Thread::sleep,
    private val wallTime: () -> Long = System::currentTimeMillis,
    private val analysis: Analysis? = null,
) {
    fun run(
        initial: Session,
        requestedEnd: () -> EndReason?,
        publish: (Session) -> Unit,
    ): CaptureResult = Capture(initial, requestedEnd, publish).run()

    private class CheckpointFailure(cause: Exception) : Exception(cause)

    /** Per-run state stays local even if a Recording is used for another attempt. */
    private inner class Capture(
        private val initial: Session,
        private val requestedEnd: () -> EndReason?,
        private val publish: (Session) -> Unit,
    ) {
        private val origin = elapsedRealtime()
        private var current = initial
        private var confirmed: Session? = null
        private var finished: Session? = null
        private var frames = 0L
        private var gapFrames = 0L
        private var lastData = 0L
        private var nextUpdate = 0L
        private var nextSave = 10_000L

        fun run(): CaptureResult = try {
            checkpoint(initial)
            val reason = record()
            checkpoint((finished ?: snapshot(elapsed())).end(reason))
            CaptureResult(confirmed)
        } catch (_: CheckpointFailure) {
            CaptureResult(confirmed, storageFailed = true)
        }

        private fun checkpoint(session: Session) {
            try {
                store.save(session)
            } catch (failure: Exception) {
                throw CheckpointFailure(failure)
            }
            confirmed = session
        }

        private fun elapsed() = (elapsedRealtime() - origin).coerceAtLeast(0)
        private fun snapshot(now: Long) = current.copy(elapsedMs = now, frames = frames, lastEpochMs = wallTime())
        private fun stopReason() = requestedEnd() ?: if (elapsed() >= initial.limitMs) EndReason.Limit else null

        private fun record(): EndReason = try {
            stopReason() ?: microphone().use { input ->
                try {
                    capture(input)
                } finally {
                    // Exclude microphone release time even when capture failed.
                    finished = snapshot(elapsed())
                }
            }
        } catch (failure: CheckpointFailure) {
            throw failure
        } catch (_: SecurityException) {
            EndReason.Permission
        } catch (_: Exception) {
            EndReason.Microphone
        }

        private fun capture(input: Microphone): EndReason {
            stopReason()?.let { return it }
            input.start()
            current = snapshot(elapsed()).recording()
            checkpoint(current)
            lastData = current.elapsedMs
            val samples = ShortArray(SAMPLE_RATE_HZ / 5)
            while (true) {
                stopReason()?.let { return it }
                val now = elapsed()
                updateProgress(input, now)?.let { return it }
                // A storage or platform call may have outlasted a stop request or deadline.
                stopReason()?.let { return it }
                readSamples(input, samples, now)?.let { return it }
            }
        }

        private fun readSamples(input: Microphone, samples: ShortArray, now: Long): EndReason? {
            val count = input.read(samples)
            if (count !in 0..samples.size) return EndReason.Microphone
            if (count == 0) {
                if (now - lastData >= 5000) return EndReason.Microphone
                waitForSamples(now)
            } else {
                val offset = frames + gapFrames
                frames += count
                analysis?.offer(snapshot(elapsed()), offset, samples, count)
                lastData = now
            }
            return null
        }

        private fun updateProgress(input: Microphone, now: Long): EndReason? {
            if (now >= nextUpdate) {
                input.problem()?.let { return it }
                publish(snapshot(now))
                nextUpdate = now + 1000
            }
            if (now >= nextSave) {
                checkpoint(snapshot(now))
                nextSave = now + 10_000
            }
            return null
        }

        private fun waitForSamples(now: Long) {
            // Measure shortfall only once the native buffer has drained.
            val missing = now * SAMPLE_RATE_HZ / 1000 - frames
            if (missing - gapFrames > SAMPLE_RATE_HZ / 4) gapFrames = missing
            pause(minOf(80, initial.limitMs - now).coerceAtLeast(1))
        }
    }
}
