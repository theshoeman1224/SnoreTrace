package org.snoretrace.app.domain

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class RecordingTest {
    private var now = 42_000L
    private val origin = now
    private val saved = mutableListOf<Session>()
    private var failWrite = -1
    private var onSave: (Session) -> Unit = {}
    private var closeDelay = 0L
    private var onClose: () -> Unit = {}
    private val store = object : SessionStore {
        override fun latest() = saved.lastOrNull()
        override fun save(session: Session) {
            if (saved.size == failWrite) throw IOException("full")
            onSave(session)
            saved += session
        }
    }
    private var starts = 0
    private var releases = 0
    private var issue: EndReason? = null
    private var onStart: () -> Unit = {}
    private var readFrames: () -> Int = { 1280 }
    private val input = object : Microphone {
        private var ready = true
        private var buffer: ShortArray? = null

        override fun start() {
            buffer = null
            ready = true
            starts++
            onStart()
        }
        override fun problem() = issue
        override fun read(samples: ShortArray): Int {
            if (buffer != null) assertSame(buffer, samples)
            buffer = samples
            assertEquals(SAMPLE_RATE_HZ / 5, samples.size)
            ready = !ready
            return if (ready) 0 else readFrames()
        }
        override fun close() {
            releases++
            now += closeDelay
            onClose()
        }
    }
    private val session = Session(1, startEpochMs = 123L, zone = "UTC")

    private fun runCapture(stop: () -> EndReason? = { null }): CaptureResult =
        Recording(
            store, { input }, elapsedRealtime = { now }, pause = { now += it },
            wallTime = { session.startEpochMs - (now - origin) },
        ).run(session, stop) {}

    @Test fun exactMonotonicLimitIgnoresWallTimeAndKeepsOneBuffer() {
        val last = runCapture().session!!
        assertEquals(60_000L, last.elapsedMs)
        assertEquals(60_000L, last.coveredMs)
        assertEquals(0L, last.gapMs)
        assertEquals(123L, last.startEpochMs)
        assertEquals(123L - 60_000, last.lastEpochMs)
        assertEquals(EndReason.Limit, last.reason)
        assertEquals(SessionState.Stopped, last.state)
        assertEquals(1, releases)
        assertEquals(listOf(0L, 0L, 10000L, 20000L, 30000L, 40000L, 50000L, 60000L),
            saved.map { it.elapsedMs })
        assertEquals(last, store.recover())
        assertEquals(8, saved.size)
    }

    @Test fun earlyStopSkipsMicrophoneAndCannotBeRelabeled() {
        val last = runCapture { EndReason.Manual }.session!!
        assertEquals(0, starts)
        assertEquals(SessionState.Stopped, last.state)
        assertThrows(IllegalStateException::class.java) { last.end(EndReason.ProcessLost) }
        assertThrows(IllegalStateException::class.java) { last.recording() }
    }

    @Test fun manualStopAccountsForMissingFramesAndClampsExcess() {
        readFrames = { 640 }
        val last = runCapture { if (now - origin >= 8000) EndReason.Manual else null }.session!!
        assertEquals(4000L, last.coveredMs)
        assertEquals(4000L, last.gapMs)
        assertEquals(0L, last.copy(frames = Long.MAX_VALUE / 1000).gapMs)
        assertEquals(1, releases)
    }

    @Test fun processLossAtStartupOrAfterCheckpointIsRecoveredOnce() {
        assertNull(store.recover())
        for (stale in listOf(session, session.recording().copy(elapsedMs = 25_000, frames = 32_000))) {
            saved += stale
            now += 90_000
            val recovered = store.recover()!!
            assertEquals(stale.end(EndReason.ProcessLost), recovered)
            assertEquals(recovered, store.recover())
            assertEquals(0, starts)
        }
    }

    @Test fun noSpaceAtStartupNeverOpensMic() {
        failWrite = 0
        assertEquals(CaptureResult(null, true), runCapture())
        assertEquals(0, starts)
    }

    @Test fun fullDiskDuringRecordingOrFinalizationKeepsOnlyDurableProgress() {
        for ((failure, expectedMs) in listOf(1 to 0L, 3 to 10000L, 7 to 50000L)) {
            saved.clear()
            failWrite = failure
            val result = runCapture()
            assertTrue(result.storageFailed)
            assertEquals(saved.last(), result.session)
            assertEquals(expectedMs, saved.last().elapsedMs)
            failWrite = -1
            assertEquals(EndReason.ProcessLost, store.recover()?.reason)
        }
        assertEquals(3, releases)
    }

    @Test fun checkpointFailureTakesPrecedenceWhenMicrophoneCloseAlsoFails() {
        failWrite = 3
        onClose = { error("release failed") }
        val result = runCapture()
        assertEquals(CaptureResult(saved.last(), storageFailed = true), result)
        assertEquals(10_000L, saved.last().elapsedMs)
        assertEquals(1, releases)
        failWrite = -1
        assertEquals(EndReason.ProcessLost, store.recover()?.reason)
    }

    @Test fun closeFailureWithoutStorageFailureFinalizesAsMicrophoneError() {
        onClose = { error("release failed") }
        val result = runCapture()
        assertFalse(result.storageFailed)
        assertEquals(EndReason.Microphone, result.session?.reason)
        assertEquals(1, releases)
    }

    @Test fun stalledOrBrokenInputFailsAndReleases() {
        for (read in listOf<() -> Int>({ 0 }, { -6 }, { error("disconnected") })) {
            readFrames = read
            assertEquals(EndReason.Microphone, runCapture().session?.reason)
        }
        assertTrue(now - origin in 5000..5080)
        assertEquals(3, releases)
    }

    @Test fun lostPermissionsAndNotificationInterruptTheAttempt() {
        issue = EndReason.Notification
        assertEquals(EndReason.Notification, runCapture().session?.reason)
        issue = null
        readFrames = { throw SecurityException() }
        val last = runCapture().session!!
        assertEquals(SessionState.Interrupted, last.state)
        assertEquals(EndReason.Permission, last.reason)
        assertEquals(2, releases)
    }

    @Test fun stopDuringPeriodicCheckpointPreventsAnotherRead() {
        var request: EndReason? = null
        onSave = {
            if (it.active && it.elapsedMs == 10_000L) request = EndReason.Manual
        }
        val last = runCapture { request }.session!!
        assertEquals(EndReason.Manual, last.reason)
        assertEquals(160_000L, last.frames)
        assertEquals(1, releases)
    }

    @Test fun deadlineDuringSaveAndSlowCleanupDoNotAddSamplesOrCleanupTime() {
        onSave = { if (it.active && it.elapsedMs == 50_000L) now += 10_000 }
        closeDelay = 3000
        val last = runCapture().session!!
        assertEquals(EndReason.Limit, last.reason)
        assertEquals(60_000L, last.elapsedMs)
        assertEquals(800_000L, last.frames)
    }

    @Test fun invalidLimitRejected() {
        assertThrows(IllegalArgumentException::class.java) { Session(0) }
        assertThrows(IllegalArgumentException::class.java) { Session(721) }
    }

    @Test fun failedInitializationStillClosesInputAndFinalizes() {
        onStart = { error("no input") }
        val result = runCapture().session!!
        assertEquals(SessionState.Failed, result.state)
        assertEquals(0L, result.frames)
        assertEquals(1, releases)
        assertEquals(result, store.recover())
    }

    @Test fun losingServiceDuringStartupReleasesWithoutReading() {
        var request: EndReason? = null
        onStart = { request = EndReason.ServiceLost }
        readFrames = { fail("unexpected read"); 0 }
        val last = runCapture { request }.session!!
        assertEquals(EndReason.ServiceLost, last.reason)
        assertEquals(1, releases)
    }

    @Test fun sleepOrSchedulingDelayCountsAgainstLimitWithoutInventingSamples() {
        readFrames = { now += 70_000; 16 }
        val last = runCapture().session!!
        assertEquals(EndReason.Limit, last.reason)
        assertEquals(70_000L, last.elapsedMs)
        assertEquals(1L, last.coveredMs)
        assertEquals(69_999L, last.gapMs)
    }
}
